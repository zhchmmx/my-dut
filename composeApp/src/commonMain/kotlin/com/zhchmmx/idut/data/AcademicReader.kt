package com.zhchmmx.idut.data

import com.zhchmmx.idut.json.JSONArray
import com.zhchmmx.idut.json.JSONObject
import com.zhchmmx.idut.json.JSONTokener
import com.zhchmmx.idut.platform.createHiddenWebEngine
import com.zhchmmx.idutmaterial.data.AuthManager
import com.zhchmmx.idutmaterial.data.ExamData
import com.zhchmmx.idutmaterial.data.ExamRecord
import com.zhchmmx.idutmaterial.data.GradeCourse
import com.zhchmmx.idutmaterial.data.GradeData
import com.zhchmmx.idutmaterial.data.SessionRefresher
import com.zhchmmx.idutmaterial.compat.platformContext
import com.zhchmmx.idutmaterial.compat.webHostOrNull
import com.zhchmmx.idutmaterial.web.AcademicKind
import com.zhchmmx.idutmaterial.web.AcademicLoadResult
import kotlinx.coroutines.delay


/**
 * 成绩 / 考试读取（自 Android 版 AcademicWebReader 移植）。
 *
 * 用移出屏幕的隐藏 WebView（Android=WebView，iOS=WKWebView）打开教务页面，
 * 等页面渲染完后注入 JS 抽取成绩表或考试数组。页面本身处理 SSO 跳转、
 * 学期选择和分页，原生层只负责把页面上已经展示的数据读出来。
 */
object AcademicReader {

    private const val MAX_ATTEMPTS = 60
    private const val INTERVAL_MS = 800L

    private const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"

    private fun targetUrl(kind: AcademicKind): String =
        if (kind == AcademicKind.GRADE) {
            "http://jxgl.dlut.edu.cn/student/for-std/grade/sheet"
        } else {
            "http://jxgl.dlut.edu.cn/student/for-std/exam-arrange"
        }

    suspend fun read(kind: AcademicKind): AcademicLoadResult {
        if (!AuthManager.isLoggedIn(platformContext())) {
            return AcademicLoadResult.NeedLogin("请先登录")
        }
        SessionRefresher.ensure(platformContext())
        AuthManager.injectSession(platformContext())

        val engine = createHiddenWebEngine(webHostOrNull(platformContext()), DESKTOP_UA)
        try {
            engine.load(targetUrl(kind))
            delay(650)

            var attempts = 0
            var loginCycles = 0
            var timeoutCycles = 0
            var navigatedToInfo = false

            while (true) {
                if (attempts >= MAX_ATTEMPTS) {
                    if (timeoutCycles < 2 && AuthManager.isLoggedIn(platformContext())) {
                        timeoutCycles += 1
                        attempts = 0
                        AuthManager.injectSession(platformContext())
                        delay(1200)
                        engine.load(targetUrl(kind))
                        delay(650)
                        continue
                    }
                    return AcademicLoadResult.Error("页面读取超时，请重试或打开网页版")
                }
                attempts += 1

                val raw = engine.evalJs(
                    SCRIPT.replace("__KIND__", if (kind == AcademicKind.GRADE) "grade" else "exam")
                )
                val payload = parsePayload(raw)
                if (payload == null) {
                    delay(INTERVAL_MS)
                    continue
                }
                if (payload.optBoolean("apiFailed")) {
                    return AcademicLoadResult.Error("成绩暂时没读到，请稍后重试")
                }
                when {
                    payload.optBoolean("needLogin") -> {
                        // 刚打开就撞到 SSO 登录页，很多次只是 CAS 多跳还没走完。
                        if (attempts <= 2) {
                            delay(900)
                        } else if (loginCycles < 2 && AuthManager.isLoggedIn(platformContext())) {
                            loginCycles += 1
                            attempts = 0
                            AuthManager.injectSession(platformContext())
                            delay(1200)
                            engine.load(targetUrl(kind))
                            delay(650)
                        } else {
                            return AcademicLoadResult.NeedLogin("登录状态已失效，请重新登录")
                        }
                    }

                    payload.optBoolean("ready") -> {
                        return when (kind) {
                            AcademicKind.GRADE -> AcademicLoadResult.Grade(parseGrade(payload))
                            AcademicKind.EXAM -> AcademicLoadResult.Exam(parseExam(payload))
                        }
                    }

                    !navigatedToInfo && attempts >= 3 -> {
                        val next = payload.optString("nextUrl")
                        if (next.isNotBlank() && next != engine.currentUrl()) {
                            navigatedToInfo = true
                            attempts = 0
                            engine.load(next)
                            delay(650)
                        } else {
                            delay(INTERVAL_MS)
                        }
                    }

                    else -> delay(INTERVAL_MS)
                }
            }
        } catch (e: Exception) {
            return AcademicLoadResult.Error("页面没能加载出来，请检查网络后重试")
        } finally {
            engine.destroy()
        }
    }

    /** Android evaluateJavascript 返回 JSON 编码结果；iOS 返回原始字符串。两者都兼容。 */
    private fun parsePayload(raw: String?): JSONObject? {
        if (raw.isNullOrBlank() || raw == "null") return null
        return runCatching {
            when (val value = JSONTokener(raw).nextValue()) {
                is String -> JSONObject(value)
                is JSONObject -> value
                else -> null
            }
        }.getOrNull()
    }

    private fun parseGrade(payload: JSONObject): GradeData {
        if (payload.optBoolean("api")) {
            val courses = mutableListOf<GradeCourse>()
            val apiCourses = payload.optJSONArray("courses") ?: JSONArray()
            for (i in 0 until apiCourses.length()) {
                val item = apiCourses.optJSONObject(i) ?: continue
                val name = item.optString("name").trim()
                if (name.isBlank()) continue
                courses += GradeCourse(
                    semester = item.optString("semester").ifBlank { "未分学期" },
                    name = name,
                    code = item.optString("code").takeIf { it.isNotBlank() },
                    credit = item.optString("credit").takeIf { it.isNotBlank() },
                    score = item.optString("score").takeIf { it.isNotBlank() },
                    gpa = item.optString("gpa").takeIf { it.isNotBlank() },
                    type = item.optString("type").takeIf { it.isNotBlank() }
                )
            }
            return GradeData(courses)
        }

        val tables = payload.optJSONArray("tables") ?: JSONArray()
        val courses = mutableListOf<GradeCourse>()
        for (i in 0 until tables.length()) {
            val table = tables.optJSONObject(i) ?: continue
            val semester = table.optString("semester").ifBlank { "未分学期" }
            val headers = table.optJSONArray("headers").toStringList()
            val rows = table.optJSONArray("rows") ?: JSONArray()
            for (j in 0 until rows.length()) {
                val cells = rows.optJSONArray(j).toStringList()
                if (cells.isEmpty()) continue
                val courseCell = cells.getOrNull(findCourseIndex(headers)) ?: cells.first()
                val name = courseCell
                    .lineSequence()
                    .firstOrNull()
                    ?.substringBefore("课程代码")
                    ?.trim()
                    .orEmpty()
                if (name.isBlank() || name.contains("合计") || name.contains("平均")) continue
                val code = Regex("课程代码\\s*[：:]\\s*([^\\s]+)")
                    .find(courseCell)?.groupValues?.getOrNull(1)
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: cellValue(cells, headers, "代码")
                courses += GradeCourse(
                    semester = semester,
                    name = name,
                    code = code,
                    credit = cellValue(cells, headers, "学分"),
                    score = cellValue(cells, headers, "成绩", exclude = "类型"),
                    gpa = cellValue(cells, headers, "绩点"),
                    type = cellValue(cells, headers, "课程性质")
                        ?: cellValue(cells, headers, "课程类别")
                        ?: cellValue(cells, headers, "修读方式")
                )
            }
        }
        return GradeData(courses)
    }

    private fun parseExam(payload: JSONObject): ExamData {
        val semesters = payload.optJSONArray("semesters").toStringList()
        val selected = payload.optString("selectedSemester").ifBlank {
            semesters.firstOrNull().orEmpty()
        }.ifBlank { "本学期" }

        val records = mutableListOf<ExamRecord>()
        val exams = payload.optJSONArray("exams")
        if (exams != null) {
            for (i in 0 until exams.length()) {
                val item = exams.optJSONObject(i) ?: continue
                val name = item.optString("courseName").ifBlank { "未知课程" }
                records += ExamRecord(
                    courseName = name,
                    courseCode = item.optString("courseCode").ifBlank { null },
                    examTime = item.optString("examTime").ifBlank { "时间待定" },
                    place = item.optString("place").ifBlank { "地点待定" },
                    seat = item.optString("seat").ifBlank { null },
                    type = item.optString("type").ifBlank { null },
                    status = item.optString("status").ifBlank { null },
                    remark = item.optString("remark").ifBlank { null }
                )
            }
        } else {
            val tables = payload.optJSONArray("tables") ?: JSONArray()
            for (i in 0 until tables.length()) {
                val table = tables.optJSONObject(i) ?: continue
                val headers = table.optJSONArray("headers").toStringList()
                val rows = table.optJSONArray("rows") ?: JSONArray()
                for (j in 0 until rows.length()) {
                    val cells = rows.optJSONArray(j).toStringList()
                    if (cells.isEmpty()) continue
                    val nameIndex = headers.indexOfFirst {
                        it.contains("课程名称") || it.contains("科目名称")
                    }.takeIf { it >= 0 }
                        ?: headers.indexOfFirst { it == "课程" }.takeIf { it >= 0 }
                        ?: 0
                    val name = cells.getOrNull(nameIndex)?.trim().orEmpty()
                    if (name.isBlank()) continue
                    records += ExamRecord(
                        courseName = name,
                        courseCode = cellValue(cells, headers, "代码"),
                        examTime = cellValue(cells, headers, "时间") ?: "时间待定",
                        place = cellValue(cells, headers, "地点")
                            ?: cellValue(cells, headers, "考场")
                            ?: "地点待定",
                        seat = cellValue(cells, headers, "座位"),
                        type = cellValue(cells, headers, "类型")
                            ?: cellValue(cells, headers, "方式"),
                        status = cellValue(cells, headers, "状态"),
                        remark = cellValue(cells, headers, "备注")
                    )
                }
            }
        }
        return ExamData(selected, records)
    }

    private fun findCourseIndex(headers: List<String>): Int {
        return headers.indexOfFirst {
            it.contains("课程信息") || it.contains("课程名称") || it.contains("科目名称")
        }.takeIf { it >= 0 }
            ?: headers.indexOfFirst { it == "课程" || it == "科目" }.takeIf { it >= 0 }
            ?: headers.indexOfFirst {
                (it.contains("课程") || it.contains("科目")) && !it.contains("代码")
            }.takeIf { it >= 0 }
            ?: 0
    }

    private fun cellValue(
        cells: List<String>,
        headers: List<String>,
        key: String,
        exclude: String? = null
    ): String? {
        val index = headers.indexOfFirst { header ->
            header.contains(key) && (exclude == null || !header.contains(exclude))
        }
        val value = cells.getOrNull(index)?.trim()
        return value?.takeIf { it.isNotBlank() }
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).map { optString(it).trim() }
    }

    private val SCRIPT = """
        (function() {
          var KIND = '__KIND__';
          function clean(s) { return (s || '').replace(/\s+/g, ' ').trim(); }
          function cell(td) { return (td && td.innerText || '').replace(/\r/g, '').trim(); }
          function needLogin() {
            try {
              if ((location.href || '').indexOf('sso.dlut.edu.cn') >= 0) return true;
              var text = (document.title || '') + '\n' + (document.body ? document.body.innerText : '');
              return /统一身份认证|登入页面|用户登录|账号登录/.test(text.slice(0, 1200));
            } catch (e) { return false; }
          }
          function headerCells(table) {
            var headRows = table.querySelectorAll('thead tr');
            var row = headRows.length ? headRows[headRows.length - 1] : null;
            if (!row) {
              var rows = table.querySelectorAll('tr');
              row = rows.length ? rows[0] : null;
            }
            return row ? Array.prototype.slice.call(row.cells).map(function(c) { return clean(c.innerText); }) : [];
          }
          function bodyRows(table) {
            var rows = table.querySelectorAll('tbody tr');
            if (rows.length) return Array.prototype.slice.call(rows);
            var all = table.querySelectorAll('tr');
            return all.length > 1 ? Array.prototype.slice.call(all).slice(1) : [];
          }
          function tableData(table) {
            var headers = headerCells(table);
            var rows = [];
            bodyRows(table).forEach(function(tr) {
              var cells = Array.prototype.slice.call(tr.cells).map(cell);
              if (!cells.length) return;
              if (cells.join(' ').indexOf('暂无') >= 0) return;
              rows.push(cells);
            });
            return {headers: headers, rows: rows};
          }
          function semesters() {
            var select = document.querySelector('select#semester')
              || document.querySelector('select[name="semester"]')
              || document.querySelector('select[name="semesterId"]');
            if (!select) return {names: [], selected: '', id: ''};
            var names = Array.prototype.slice.call(select.options)
              .map(function(o) { return clean(o.text); })
              .filter(function(t) { return t && t !== '...'; });
            return {
              names: names,
              selected: select.options.length ? clean(select.options[select.selectedIndex].text) : '',
              id: select.value || ''
            };
          }
          function studentId() {
            var m = (location.href || '').match(/\/info\/([0-9]+)/);
            if (m) return m[1];
            var input = document.querySelector('input[name="studentId"], input#studentId');
            if (input && input.value) return String(input.value);
            var html = document.documentElement ? document.documentElement.innerHTML : '';
            var m2 = html.match(/studentId['"]?\s*[:=]\s*['"]?([0-9]+)/);
            return m2 ? m2[1] : '';
          }
          function apiGet(path) {
            try {
              var xhr = new XMLHttpRequest();
              xhr.open('GET', path, false);
              xhr.withCredentials = true;
              xhr.setRequestHeader('Accept', 'application/json, text/plain, */*');
              xhr.setRequestHeader('X-Requested-With', 'XMLHttpRequest');
              xhr.send(null);
              if (xhr.status >= 200 && xhr.status < 300 && xhr.responseText) {
                var raw = xhr.responseText.trim();
                if (raw.charAt(0) !== '{' && raw.charAt(0) !== '[') return null;
                return JSON.parse(raw);
              }
            } catch (e) {}
            return null;
          }
          function firstValue(obj, keys) {
            if (!obj) return '';
            for (var i = 0; i < keys.length; i++) {
              var value = obj[keys[i]];
              if (value !== undefined && value !== null && value !== '') return value;
            }
            return '';
          }
          function programCourses() {
            var std = apiGet('/student/for-std/student-portrait/getStdInfo?bizTypeAssoc=2&cultivateTypeAssoc=1');
            if (!std) return null;
            var student = std.student || std.data || std.result || std;
            if (student.student) student = student.student;
            var id = firstValue(student, ['id', 'studentId', 'student_id']);
            if (!id) {
              var m = (location.href || '').match(/\/info\/([0-9]+)/);
              if (m) id = m[1];
            }
            if (!id) return null;
            var grades = apiGet('/student/for-std/student-portrait/getMyGradesByProgram?studentAssoc=' + encodeURIComponent(String(id)));
            if (!grades) return null;
            var envelope = grades.data || grades.result || grades;
            if (envelope.success === false) return null;
            var model = grades.model || envelope.model || envelope;
            if (!model) return null;
            var modules = model.moduleList || model.module_list;
            var outer = model.outerCourseList || model.outer_course_list;
            if (!modules && !outer) return null;
            modules = modules || [];
            outer = outer || [];
            var out = [];
            function addCourse(course, semester) {
              if (!course) return;
              var name = firstValue(course, ['nameZh', 'name', 'courseNameZh', 'courseName', 'course_name']);
              if (!name) return;
              var credit = firstValue(course, ['credits', 'credit', 'creditStr']);
              var score = firstValue(course, ['gradeStr', 'score', 'grade', 'scoreStr']);
              var point = firstValue(course, ['gp', 'gpa', 'gradePoint']);
              var type = firstValue(course, ['finalResultType', 'courseType', 'type', 'courseTypeName']);
              out.push({
                semester: String(semester || firstValue(course, ['termName', 'semester', 'term', 'semesterName']) || ''),
                name: String(name),
                code: String(firstValue(course, ['code', 'courseCode', 'course_code']) || ''),
                credit: credit === '' ? '' : String(credit),
                score: score === '' ? '' : String(score),
                gpa: point === '' ? '' : String(point),
                type: type === '' ? '' : String(type)
              });
            }
            modules.forEach(function(module) {
              var semester = firstValue(module, ['nameZh', 'name', 'termName', 'semester', 'title']);
              var list = module.allCourseList || module.courseList || module.courses || [];
              list.forEach(function(course) { addCourse(course, semester); });
            });
            outer.forEach(function(course) { addCourse(course, ''); });
            return out;
          }
          function nextUrl(kind) {
            var base = (kind === 'grade') ? 'grade/sheet' : 'exam-arrange';
            var link = document.querySelector('a[href*="/' + base + '/info/"]');
            if (link && link.href) return link.href;
            var sid = studentId();
            if (!sid) return '';
            var sem = semesters();
            var url = location.origin + '/student/for-std/' + base + '/info/' + sid;
            if (kind === 'exam' && sem.id) url += '?semesterId=' + encodeURIComponent(sem.id);
            return url;
          }

          try {
            var body = document.body ? document.body.innerText : '';
            if (KIND === 'exam' && window.studentExamInfoVms && Array.isArray(window.studentExamInfoVms)) {
              var sem = semesters();
              var exams = window.studentExamInfoVms.map(function(r) {
                var course = r.course || {};
                var ep = r.examPlace || {};
                var campus = r.requiredCampus || {};
                var type = r.examType || {};
                var place = ep.arrangedExamPlace || r.room || '';
                if (!place) place = [campus.nameZh || '', r.room || ''].filter(Boolean).join(' ');
                return {
                  courseName: course.nameZh || course.name || r.courseName || '',
                  courseCode: course.code || '',
                  examTime: r.examTime || r.examTimeStr || '',
                  place: place,
                  seat: r.alphabetSeatNo || r.seatNo || '',
                  type: type.nameZh || '',
                  status: r.examStatusStr || (r.examStatus && (r.examStatus['${'$'}name'] || r.examStatus.nameZh)) || '',
                  remark: r.remark || ''
                };
              });
              return JSON.stringify({
                ready: true,
                needLogin: false,
                semesters: sem.names,
                selectedSemester: sem.selected,
                exams: exams
              });
            }

            if (KIND === 'grade') {
              var apiCourses = programCourses();
              if (apiCourses === null) {
                if (needLogin()) {
                  return JSON.stringify({ready: false, needLogin: true});
                }
                return JSON.stringify({
                  ready: true,
                  needLogin: false,
                  api: true,
                  apiFailed: true,
                  courses: []
                });
              }
              return JSON.stringify({
                ready: true,
                needLogin: false,
                api: true,
                courses: apiCourses
              });
            }

            var examTables = Array.prototype.slice.call(document.querySelectorAll('table')).filter(function(t) {
              var text = t.innerText || '';
              return /考试|考场|课程|时间|地点/.test(text) && t.querySelectorAll('tr').length > 1;
            });
            if (examTables.length) {
              var sem = semesters();
              var out = examTables.slice(0, 2).map(function(table) {
                var data = tableData(table);
                return {headers: data.headers, rows: data.rows};
              });
              return JSON.stringify({
                ready: true,
                needLogin: false,
                semesters: sem.names,
                selectedSemester: sem.selected,
                tables: out
              });
            }
            if (/暂无考试|暂无数据|没有考试/.test(body)) {
              var sem = semesters();
              return JSON.stringify({
                ready: true,
                needLogin: false,
                semesters: sem.names,
                selectedSemester: sem.selected,
                exams: []
              });
            }
            if (needLogin()) {
              return JSON.stringify({ready: false, needLogin: true});
            }
            return JSON.stringify({ready: false, needLogin: false, nextUrl: nextUrl('exam')});
          } catch (e) {
            return JSON.stringify({ready: false, needLogin: false, error: String(e)});
          }
        })();
    """.trimIndent()
}