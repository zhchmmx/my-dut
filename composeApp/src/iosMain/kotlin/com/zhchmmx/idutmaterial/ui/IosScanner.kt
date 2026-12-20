@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.zhchmmx.idutmaterial.ui

import com.zhchmmx.idutmaterial.compat.platformContext
import com.zhchmmx.idutmaterial.compat.rootViewController
import com.zhchmmx.idutmaterial.compat.toast
import kotlinx.cinterop.ObjCAction
import kotlinx.cinterop.useContents
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVAuthorizationStatusNotDetermined
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureMetadataOutput
import platform.AVFoundation.AVCaptureMetadataOutputObjectsDelegateProtocol
import platform.AVFoundation.AVCaptureOutput
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureSessionPresetHigh
import platform.AVFoundation.AVCaptureTorchModeOff
import platform.AVFoundation.AVCaptureTorchModeOn
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVMetadataMachineReadableCodeObject
import platform.AVFoundation.AVMetadataObjectTypeCode128Code
import platform.AVFoundation.AVMetadataObjectTypeEAN13Code
import platform.AVFoundation.AVMetadataObjectTypeQRCode
import platform.CoreGraphics.CGRectMake
import platform.ObjectiveC.NSSelectorFromString
import platform.UIKit.*
import platform.UIKit.NSTextAlignmentCenter
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * iOS 扫码：用系统 AVFoundation 取景并识别二维码。
 *
 * 不引入第三方扫码库，和 Android 的 CameraX + ML Kit 一样直接在原生层完成识别，
 * 识别结果再交回 WKWebView 的 whistle 桥。
 */
internal object IosScanner {
    private var activeController: IosScanViewController? = null

    fun scan(onResult: (String?, String?) -> Unit) {
        dispatch_async(dispatch_get_main_queue()) {
            when (AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo)) {
                AVAuthorizationStatusAuthorized -> presentScan(onResult)
                AVAuthorizationStatusNotDetermined -> {
                    AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { granted ->
                        dispatch_async(dispatch_get_main_queue()) {
                            if (granted) {
                                presentScan(onResult)
                            } else {
                                toast(platformContext(), "没有相机权限，扫不了码")
                                onResult(null, null)
                            }
                        }
                    }
                }
                else -> {
                    toast(platformContext(), "没有相机权限，扫不了码")
                    onResult(null, null)
                }
            }
        }
    }

    private fun presentScan(onResult: (String?, String?) -> Unit) {
        if (activeController != null) {
            toast(platformContext(), "已有扫码任务")
            onResult(null, null)
            return
        }
        val host = topViewController()
        if (host == null) {
            toast(platformContext(), "相机暂时打不开")
            onResult(null, null)
            return
        }
        val controller = IosScanViewController { value, format ->
            activeController = null
            onResult(value, format)
        }
        controller.modalPresentationStyle = UIModalPresentationFullScreen
        activeController = controller
        host.presentViewController(controller, animated = true, completion = null)
    }

    private fun topViewController(): UIViewController? {
        var top = rootViewController()
        while (top?.presentedViewController != null) {
            top = top.presentedViewController
        }
        return top
    }
}

private class IosScanViewController(
    private val onFinish: (String?, String?) -> Unit
) : UIViewController(nibName = null, bundle = null), AVCaptureMetadataOutputObjectsDelegateProtocol {

    private val session = AVCaptureSession()
    private val metadataOutput = AVCaptureMetadataOutput()
    private var previewLayer: AVCaptureVideoPreviewLayer? = null
    private var cameraDevice: AVCaptureDevice? = null
    private var torchOn = false
    private var configured = false
    private var started = false
    private var finished = false

    private val dimTop = UIView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0))
    private val dimBottom = UIView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0))
    private val dimLeft = UIView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0))
    private val dimRight = UIView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0))
    private val cornerViews = List(8) { UIView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0)) }
    private val titleLabel = UILabel(frame = CGRectMake(0.0, 0.0, 0.0, 0.0))
    private val statusLabel = UILabel(frame = CGRectMake(0.0, 0.0, 0.0, 0.0))
    private val closeButton = UILabel(frame = CGRectMake(0.0, 0.0, 0.0, 0.0))
    private val torchButton = UILabel(frame = CGRectMake(0.0, 0.0, 0.0, 0.0))

    override fun viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor.blackColor

        configured = configureCamera()
        if (configured) {
            val layer = AVCaptureVideoPreviewLayer(session = session)
            layer.videoGravity = AVLayerVideoGravityResizeAspectFill
            layer.frame = view.bounds
            view.layer.addSublayer(layer)
            previewLayer = layer
        }
        buildUi()
    }

    private fun buildUi() {
        val dimColor = UIColor.blackColor.colorWithAlphaComponent(0.65)
        listOf(dimTop, dimBottom, dimLeft, dimRight).forEach { dim ->
            dim.backgroundColor = dimColor
            dim.userInteractionEnabled = false
            view.addSubview(dim)
        }
        cornerViews.forEach { line ->
            line.backgroundColor = UIColor.whiteColor
            line.userInteractionEnabled = false
            view.addSubview(line)
        }

        titleLabel.text = "扫一扫"
        titleLabel.textColor = UIColor.whiteColor
        titleLabel.font = UIFont.systemFontOfSize(18.0)
        titleLabel.textAlignment = NSTextAlignmentCenter
        view.addSubview(titleLabel)

        statusLabel.text = "把二维码放进框内，自动识别"
        statusLabel.textColor = UIColor.whiteColor
        statusLabel.font = UIFont.systemFontOfSize(14.0)
        statusLabel.textAlignment = NSTextAlignmentCenter
        view.addSubview(statusLabel)

        closeButton.text = "关闭"
        closeButton.textColor = UIColor.whiteColor
        closeButton.font = UIFont.systemFontOfSize(15.0)
        closeButton.textAlignment = NSTextAlignmentCenter
        closeButton.backgroundColor = UIColor.colorWithWhite(0.0, 0.45)
        closeButton.layer.cornerRadius = 18.0
        closeButton.clipsToBounds = true
        closeButton.userInteractionEnabled = true
        closeButton.addGestureRecognizer(
            UITapGestureRecognizer(
                target = this,
                action = NSSelectorFromString("closeTapped")
            )
        )
        view.addSubview(closeButton)

        torchButton.text = "手电筒"
        torchButton.textColor = UIColor.whiteColor
        torchButton.font = UIFont.systemFontOfSize(15.0)
        torchButton.textAlignment = NSTextAlignmentCenter
        torchButton.backgroundColor = UIColor.colorWithWhite(0.0, 0.45)
        torchButton.layer.cornerRadius = 22.0
        torchButton.clipsToBounds = true
        torchButton.userInteractionEnabled = true
        torchButton.hidden = cameraDevice?.hasTorch != true
        torchButton.addGestureRecognizer(
            UITapGestureRecognizer(
                target = this,
                action = NSSelectorFromString("torchTapped")
            )
        )
        view.addSubview(torchButton)
    }

    private fun configureCamera(): Boolean {
        val device = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo) ?: return false
        val input = AVCaptureDeviceInput.deviceInputWithDevice(device, null) as? AVCaptureDeviceInput
            ?: return false
        session.beginConfiguration()
        session.sessionPreset = AVCaptureSessionPresetHigh
        if (!session.canAddInput(input)) {
            session.commitConfiguration()
            return false
        }
        session.addInput(input)
        if (!session.canAddOutput(metadataOutput)) {
            session.commitConfiguration()
            return false
        }
        session.addOutput(metadataOutput)
        metadataOutput.setMetadataObjectsDelegate(this, dispatch_get_main_queue())
        metadataOutput.metadataObjectTypes = listOf(
            AVMetadataObjectTypeQRCode,
            AVMetadataObjectTypeCode128Code,
            AVMetadataObjectTypeEAN13Code
        )
        session.commitConfiguration()
        cameraDevice = device
        return true
    }

    override fun viewDidAppear(animated: Boolean) {
        super.viewDidAppear(animated)
        if (!configured) {
            failAndClose("相机初始化失败")
            return
        }
        torchButton.hidden = cameraDevice?.hasTorch != true
        if (!started) {
            started = true
            session.startRunning()
        }
    }

    override fun viewWillDisappear(animated: Boolean) {
        super.viewWillDisappear(animated)
        stopCamera()
    }

    override fun viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        val width = view.bounds.useContents { size.width }
        val height = view.bounds.useContents { size.height }
        val safeTop = view.safeAreaInsets.useContents { top }
        val safeBottom = view.safeAreaInsets.useContents { bottom }
        previewLayer?.frame = view.bounds

        val side = minOf(width * 0.72, height * 0.50)
        val left = (width - side) / 2.0
        val top = (height - side) / 2.0
        val right = left + side
        val bottom = top + side

        dimTop.setFrame(CGRectMake(0.0, 0.0, width, top))
        dimBottom.setFrame(CGRectMake(0.0, bottom, width, height - bottom))
        dimLeft.setFrame(CGRectMake(0.0, top, left, side))
        dimRight.setFrame(CGRectMake(right, top, width - right, side))

        val thickness = 3.0
        val corner = side * 0.14
        cornerViews[0].setFrame(CGRectMake(left, top, corner, thickness))
        cornerViews[1].setFrame(CGRectMake(left, top, thickness, corner))
        cornerViews[2].setFrame(CGRectMake(right - corner, top, corner, thickness))
        cornerViews[3].setFrame(CGRectMake(right - thickness, top, thickness, corner))
        cornerViews[4].setFrame(CGRectMake(left, bottom - thickness, corner, thickness))
        cornerViews[5].setFrame(CGRectMake(left, bottom - corner, thickness, corner))
        cornerViews[6].setFrame(CGRectMake(right - corner, bottom - thickness, corner, thickness))
        cornerViews[7].setFrame(CGRectMake(right - thickness, bottom - corner, thickness, corner))

        titleLabel.setFrame(CGRectMake(0.0, safeTop + 16.0, width, 24.0))
        statusLabel.setFrame(CGRectMake(0.0, safeTop + 44.0, width, 20.0))
        closeButton.setFrame(CGRectMake(20.0, safeTop + 12.0, 64.0, 36.0))
        torchButton.setFrame(
            CGRectMake((width - 112.0) / 2.0, height - safeBottom - 72.0 - 44.0, 112.0, 44.0)
        )
    }

    override fun captureOutput(
        output: AVCaptureOutput,
        didOutputMetadataObjects: List<*>,
        fromConnection: AVCaptureConnection
    ) {
        if (finished) return
        val best = didOutputMetadataObjects
            .filterIsInstance<AVMetadataMachineReadableCodeObject>()
            .firstOrNull { !it.stringValue.isNullOrBlank() } ?: return
        val value = best.stringValue ?: return
        val format = when (best.type) {
            AVMetadataObjectTypeQRCode -> "QR_CODE"
            AVMetadataObjectTypeCode128Code -> "CODE_128"
            AVMetadataObjectTypeEAN13Code -> "EAN_13"
            else -> "UNKNOWN"
        }
        complete(value, format)
    }

    @ObjCAction
    fun closeTapped() {
        complete(null, null)
    }

    @ObjCAction
    fun torchTapped() {
        val cam = cameraDevice ?: return
        if (!cam.hasTorch) return
        try {
            if (!cam.lockForConfiguration(null)) return
            cam.torchMode = if (torchOn) AVCaptureTorchModeOff else AVCaptureTorchModeOn
            cam.unlockForConfiguration()
            torchOn = !torchOn
            torchButton.text = if (torchOn) "关闭手电" else "手电筒"
        } catch (_: Throwable) {
            // 少数设备手电筒不可用，忽略即可。
        }
    }

    private fun stopCamera() {
        if (torchOn) {
            val cam = cameraDevice
            if (cam != null) {
                try {
                    if (cam.lockForConfiguration(null)) {
                        cam.torchMode = AVCaptureTorchModeOff
                        cam.unlockForConfiguration()
                    }
                } catch (_: Throwable) {
                }
            }
            torchOn = false
        }
        session.stopRunning()
    }

    private fun complete(value: String?, format: String?) {
        if (finished) return
        finished = true
        stopCamera()
        dismissViewControllerAnimated(true) {
            onFinish(value, format)
        }
    }

    private fun failAndClose(message: String) {
        if (finished) return
        finished = true
        stopCamera()
        dismissViewControllerAnimated(true) {
            toast(platformContext(), message)
            onFinish(null, null)
        }
    }
}
