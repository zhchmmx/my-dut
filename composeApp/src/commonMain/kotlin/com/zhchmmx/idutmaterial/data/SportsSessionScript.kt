package com.zhchmmx.idutmaterial.data

/**
 * 体育平台登录态抓取脚本。
 *
 * 平台页面登录成功后，token 不一定在固定的 localStorage 键里，有时在嵌套 JSON、
 * sessionStorage、iframe 或 Cookie 中。这里沿用 Android 版验证过的扫描逻辑，
 * 让 iOS 的 WKWebView 和 Android WebView 抓到同一份 token/userId/apiBase。
 */
object SportsSessionScript {
    const val SCRIPT = """
        (function() {
          function dump(store) {
            var out = {};
            try {
              for (var i = 0; i < store.length; i++) {
                var k = store.key(i);
                out[k] = store.getItem(k);
              }
            } catch (e) {}
            return out;
          }
          function merge(target, src) {
            for (var k in src) {
              if (target[k] == null) target[k] = src[k];
            }
          }
          function norm(k) {
            return String(k || '').toLowerCase().replace(/[^a-z0-9]/g, '');
          }
          var local = {};
          var session = {};
          var frameLocal = {};
          try { local = dump(localStorage); } catch (e) {}
          try { session = dump(sessionStorage); } catch (e) {}
          try {
            for (var fi = 0; fi < window.frames.length; fi++) {
              try {
                var fl = dump(window.frames[fi].localStorage);
                for (var fk in fl) {
                  if (frameLocal[fk] == null) frameLocal[fk] = fl[fk];
                }
              } catch (e2) {}
            }
          } catch (e3) {}
          var merged = {};
          merge(merged, frameLocal);
          merge(merged, session);
          merge(merged, local);

          function pickString(obj, names, minLength) {
            var best = '';
            for (var k in obj) {
              var value = obj[k];
              if (typeof value !== 'string') continue;
              var nk = norm(k);
              for (var i = 0; i < names.length; i++) {
                if (nk === names[i] || nk.indexOf(names[i]) >= 0) {
                  var v = value.trim();
                  if (v.length >= minLength && v.toLowerCase() !== 'null' &&
                      v.toLowerCase() !== 'undefined') {
                    if (nk === names[i]) return v;
                    if (!best) best = v;
                  }
                }
              }
            }
            return best;
          }

          function scanObject(obj, names, minLength, depth) {
            if (!obj || depth > 3) return '';
            if (typeof obj === 'string') {
              var text = obj.trim();
              if ((text.indexOf('{') === 0) || (text.indexOf('[') === 0)) {
                try { return scanObject(JSON.parse(text), names, minLength, depth + 1); } catch (e) {}
              }
              return '';
            }
            if (typeof obj !== 'object') return '';
            var direct = pickString(obj, names, minLength);
            if (direct) return direct;
            for (var k in obj) {
              var v = obj[k];
              if (typeof v === 'string' && (v.indexOf('{') === 0 || v.indexOf('[') === 0)) {
                try {
                  var nested = scanObject(JSON.parse(v), names, minLength, depth + 1);
                  if (nested) return nested;
                } catch (e) {}
              } else if (v && typeof v === 'object') {
                var nested2 = scanObject(v, names, minLength, depth + 1);
                if (nested2) return nested2;
              }
            }
            return '';
          }

          var tokenNames = [
            'tokenmobile', 'token', 'accesstoken', 'authorization',
            'authtoken', 'satoken', 'iscptoken', 'xtoken'
          ];
          var userNames = [
            'userid', 'userid', 'uid', 'studentnumber', 'studentid',
            'studentcode', 'useraccount'
          ];
          var native = {};
          try { native = window.__iscpAuth || {}; } catch (e4) {}
          // 页面真实请求带出去的 token 才是准的；localStorage 里经常是上一轮的旧值。
          var live = {};
          try { live = window.__idutSportsAuth || {}; } catch (e4b) {}
          var liveFresh = !!((live.raw || live.token) && live.at && (Date.now() - live.at) < 600000);
          // 一定用 raw：Authorization 可能带 "Bearer " 前缀，平台按原值校验。
          var token = liveFresh ? String(live.raw || live.token) : '';
          var tokenSource = token ? 'live' : 'storage';
          if (!token) token = pickString(merged, tokenNames, 8);
          if (!token) token = scanObject(merged, tokenNames, 8, 0);
          if (!token) token = pickString(native, ['token', 'authorization', 'tokenmobile'], 8);
          // 页面真实请求里的 userId 最准（可能是内部 id，不是学号）。
          var userId = liveFresh && live.userId ? String(live.userId) : '';
          if (!userId) userId = pickString(merged, userNames, 1);
          if (!userId) userId = scanObject(merged, userNames, 1, 0);
          if (!userId) userId = pickString(native, ['userid', 'user_id', 'uid'], 1);

          function cookieValue(names) {
            var result = '';
            try {
              var parts = (document.cookie || '').split(';');
              for (var i = 0; i < parts.length; i++) {
                var part = parts[i].trim();
                var eq = part.indexOf('=');
                if (eq < 0) continue;
                var key = norm(part.substring(0, eq));
                for (var j = 0; j < names.length; j++) {
                  if (key === names[j] || key.indexOf(names[j]) >= 0) {
                    var value = decodeURIComponent(part.substring(eq + 1));
                    if (value && value.length >= 1) result = value;
                  }
                }
              }
            } catch (e5) {}
            return result;
          }
          if (!token) token = cookieValue(tokenNames);
          if (!userId) userId = cookieValue(userNames);

          var path = '';
          try { path = location.pathname || ''; } catch (e6) {}
          var marker = path.indexOf('/mobilenew');
          var prefix = '/mobilenew/';
          if (marker >= 0) {
            prefix = path.substring(0, marker) + '/mobilenew/';
          } else {
            marker = path.indexOf('/mobile');
            if (marker >= 0) {
              prefix = path.substring(0, marker) + '/mobile/';
            } else {
              prefix = '/mobile/';
            }
          }
          // 优先用当前页面 URL：落脚页就是 /mobilenew/，直接得到网关根 + mobilenew。
          // live.base 只在它是平台接口时才采纳，且必须和当前页面在同一个包装前缀下，
          // 否则 /cas/mobileCheckJump 之类的中间页会把前缀带偏。
          var apiBase = '';
          try { apiBase = location.origin + prefix; } catch (e7) {}
          if (live.base) {
            var lb = String(live.base);
            var sameTunnel = apiBase.indexOf('/http-8081/') < 0 || lb.indexOf('/http-8081/') >= 0;
            if (sameTunnel) { apiBase = lb; }
          }
          var localKeys = [];
          try { localKeys = Object.keys(local).slice(0, 40); } catch (e8) {}
          var sessionKeys = [];
          try { sessionKeys = Object.keys(session).slice(0, 40); } catch (e9) {}
          return JSON.stringify({
            token: token,
            userId: userId,
            apiBase: apiBase,
            tokenSource: tokenSource,
            authHeader: String(live.header || ''),
            userAgent: String(live.userAgent || ''),
            bodyKeys: String(live.bodyKeys || ''),
            authAt: Number(live.at || 0),
            authStatus: Number(live.status || 0),
            authAbnormal: String(live.abnormal || ''),
            authBase: String(live.base || ''),
            lastApiUrl: String(live.lastApiUrl || ''),
            recentApi: ((live.recentApi || []).join(' ')).substring(0, 400),
            configBase: (function () {
              try {
                var c = window.serverConfig;
                return c ? String(c.BASE_URL || '') : '';
              } catch (eCfg) { return ''; }
            })(),
            liveUrl: String(live.url || ''),
            localKeys: localKeys,
            sessionKeys: sessionKeys,
            hasNativeToken: !!(native && (native.token || native.authorization)),
            url: String(location.href || '')
          });
        })();
    """
}
