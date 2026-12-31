import SwiftUI
import UIKit
import WebKit

struct ContentView: View {
    @State private var isCaptured: Bool = UIScreen.main.isCaptured

    var body: some View {
        ZStack {
            Color(red: 0.027, green: 0.027, blue: 0.047).ignoresSafeArea()

            #if targetEnvironment(simulator)
            VStack(spacing: 12) {
                Text("Security Shield Active")
                    .font(.title2.bold())
                    .foregroundColor(.red)
                Text("AsiaFlix Prime cannot run inside an iOS Simulator. Please run on a real iPhone or iPad.")
                    .multilineTextAlignment(.center)
                    .foregroundColor(.gray)
                    .padding(.horizontal, 28)
            }
            #else
            SecureWebViewContainer(isCaptured: $isCaptured)
                .ignoresSafeArea()

            if isCaptured {
                Color.black.ignoresSafeArea()
                    .overlay(
                        VStack(spacing: 10) {
                            Image(systemName: "lock.shield.fill")
                                .font(.system(size: 42))
                                .foregroundColor(.red)
                            Text("Screen Recording Detected")
                                .font(.headline)
                                .foregroundColor(.white)
                            Text("Playback is hidden while screen recording or mirroring is active.")
                                .font(.subheadline)
                                .foregroundColor(.gray)
                                .multilineTextAlignment(.center)
                                .padding(.horizontal, 28)
                        }
                    )
            }
            #endif
        }
        .onReceive(NotificationCenter.default.publisher(for: UIScreen.capturedDidChangeNotification)) { _ in
            isCaptured = UIScreen.main.isCaptured
        }
    }
}

/// Wraps WKWebView inside Apple's UITextField secure canvas layer so screenshots & screen recordings capture solid black.
final class SecureContainerView: UIView {
    private let secureField = UITextField()
    private var secureCanvas: UIView?

    override init(frame: CGRect) {
        super.init(frame: frame)
        backgroundColor = UIColor(red: 0.027, green: 0.027, blue: 0.047, alpha: 1.0)
        secureField.isSecureTextEntry = true
        secureField.isUserInteractionEnabled = false
        secureField.backgroundColor = .clear

        if let canvas = secureField.subviews.first {
            canvas.isUserInteractionEnabled = true
            canvas.frame = bounds
            canvas.autoresizingMask = [.flexibleWidth, .flexibleHeight]
            addSubview(canvas)
            secureCanvas = canvas
        }
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    func attachProtectedChild(_ child: UIView) {
        let host = secureCanvas ?? self
        child.frame = host.bounds
        child.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        host.addSubview(child)
    }
}

struct SecureWebViewContainer: UIViewRepresentable {
    @Binding var isCaptured: Bool

    func makeCoordinator() -> Coordinator {
        Coordinator(isCaptured: $isCaptured)
    }

    func makeUIView(context: Context) -> SecureContainerView {
        let container = SecureContainerView()

        let config = WKWebViewConfiguration()
        config.allowsInlineMediaPlayback = true
        config.mediaTypesRequiringUserActionForPlayback = []
        config.allowsAirPlayForMediaPlayback = false
        config.allowsPictureInPictureMediaPlayback = false
        config.websiteDataStore = .default()

        let webView = WKWebView(frame: .zero, configuration: config)
        webView.navigationDelegate = context.coordinator
        webView.isOpaque = false
        webView.backgroundColor = UIColor(red: 0.027, green: 0.027, blue: 0.047, alpha: 1.0)
        webView.scrollView.backgroundColor = UIColor(red: 0.027, green: 0.027, blue: 0.047, alpha: 1.0)
        webView.customUserAgent = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Mobile/15E148 AsiaFlixNativeIOS/2.8"

        context.coordinator.attach(webView: webView)
        container.attachProtectedChild(webView)

        if let url = URL(string: "https://asiaflixprime.pages.dev/") {
            webView.load(URLRequest(url: url))
        }
        return container
    }

    func updateUIView(_ uiView: SecureContainerView, context: Context) {}

    final class Coordinator: NSObject, WKNavigationDelegate {
        @Binding var isCaptured: Bool
        private weak var webView: WKWebView?
        private var observers: [NSObjectProtocol] = []

        init(isCaptured: Binding<Bool>) {
            _isCaptured = isCaptured
        }

        func attach(webView: WKWebView) {
            self.webView = webView
            let recObs = NotificationCenter.default.addObserver(
                forName: UIScreen.capturedDidChangeNotification,
                object: nil,
                queue: .main
            ) { [weak self] _ in
                guard let self else { return }
                let active = UIScreen.main.isCaptured
                self.isCaptured = active
                self.notifyWebCapture(active: active, kind: "recording")
            }
            let ssObs = NotificationCenter.default.addObserver(
                forName: UIApplication.userDidTakeScreenshotNotification,
                object: nil,
                queue: .main
            ) { [weak self] _ in
                self?.notifyWebCapture(active: true, kind: "screenshot")
            }
            observers = [recObs, ssObs]
        }

        deinit {
            observers.forEach { NotificationCenter.default.removeObserver($0) }
        }

        private func notifyWebCapture(active: Bool, kind: String) {
            let js = "if (typeof window.__ASIAFLIX_ON_IOS_CAPTURE__ === 'function') { window.__ASIAFLIX_ON_IOS_CAPTURE__(\(active ? "true" : "false"), '\(kind)'); }"
            webView?.evaluateJavaScript(js, completionHandler: nil)
        }

        func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
            webView.evaluateJavaScript("window.__ASIAFLIX_VIRTUAL_ENV__ = false;", completionHandler: nil)
            if UIScreen.main.isCaptured {
                notifyWebCapture(active: true, kind: "recording")
            }
        }

        func webView(
            _ webView: WKWebView,
            decidePolicyFor navigationAction: WKNavigationAction,
            decisionHandler: @escaping (WKNavigationActionPolicy) -> Void
        ) {
            if let url = navigationAction.request.url {
                let s = url.absoluteString
                if s.hasPrefix("https://asiaflixprime.pages.dev") || s.hasPrefix("about:") {
                    decisionHandler(.allow)
                    return
                }
                if url.scheme == "tg" || s.contains("t.me/") || s.contains("apps.apple.com") || s.contains("filenext") || s.contains("terabox") || s.contains("1024tera") {
                    UIApplication.shared.open(url, options: [:], completionHandler: nil)
                    decisionHandler(.cancel)
                    return
                }
            }
            decisionHandler(.allow)
        }
    }
}
