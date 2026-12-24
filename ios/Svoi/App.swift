import UIKit
import WebKit

let home = URL(string: "https://kar3m1.github.io/svoi/")!

@main
final class AppDelegate: UIResponder, UIApplicationDelegate {
    var window: UIWindow?

    func application(_ app: UIApplication, didFinishLaunchingWithOptions o: [UIApplication.LaunchOptionsKey: Any]?) -> Bool {
        window = UIWindow(frame: UIScreen.main.bounds)
        window?.rootViewController = Main()
        window?.makeKeyAndVisible()
        return true
    }
}

final class Main: UIViewController, WKNavigationDelegate, WKUIDelegate, WKScriptMessageHandler {
    private var web: WKWebView!
    private var files: [String: (url: URL, out: FileHandle)] = [:]
    private var retry: Timer?

    // Мост: страница узнаёт, что она внутри приложения, и отдаёт файлы для сохранения
    private let bridge = """
    if (location.origin === 'https://kar3m1.github.io') { let n = 0; const p = m => webkit.messageHandlers.svoi.postMessage(m);
    window.SvoiApp = { push: false, notif: () => 'denied', askNotif() {}, register() {}, unregister() {}, color: c => p({ t: 'color', c }),
      fileStart(name) { const id = String(++n); p({ t: 'start', id, name }); return id }, fileChunk: (id, data) => p({ t: 'chunk', id, data }), fileEnd: id => p({ t: 'end', id }) }; }
    """

    override var preferredStatusBarStyle: UIStatusBarStyle { .lightContent }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor(red: 0x4a / 255, green: 0x12 / 255, blue: 0x38 / 255, alpha: 1)
        let c = WKWebViewConfiguration()
        c.allowsInlineMediaPlayback = true
        c.mediaTypesRequiringUserActionForPlayback = []
        // Свой домен: данные не стираются системой через неделю, работает запуск без сети
        c.limitsNavigationsToAppBoundDomains = true
        c.userContentController.addUserScript(WKUserScript(source: bridge, injectionTime: .atDocumentStart, forMainFrameOnly: true))
        c.userContentController.add(self, name: "svoi")
        web = WKWebView(frame: view.bounds, configuration: c)
        web.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        web.isOpaque = false
        web.backgroundColor = .clear
        web.scrollView.backgroundColor = .clear
        web.scrollView.bounces = false
        web.scrollView.contentInsetAdjustmentBehavior = .never
        web.allowsLinkPreview = false
        web.navigationDelegate = self
        web.uiDelegate = self
        view.addSubview(web)
        web.load(URLRequest(url: home))
    }

    private func ours(_ u: URL?) -> Bool { u?.scheme == "https" && u?.host == home.host && (u?.path.hasPrefix("/svoi") ?? false) }

    func webView(_ w: WKWebView, decidePolicyFor a: WKNavigationAction, decisionHandler done: @escaping (WKNavigationActionPolicy) -> Void) {
        guard let u = a.request.url, a.targetFrame?.isMainFrame != false else { return done(.allow) }
        if ours(u) || u.scheme == "about" { return done(.allow) }
        if ["http", "https"].contains(u.scheme ?? "") { UIApplication.shared.open(u) }
        done(.cancel)
    }

    func webView(_ w: WKWebView, createWebViewWith c: WKWebViewConfiguration, for a: WKNavigationAction, windowFeatures: WKWindowFeatures) -> WKWebView? {
        if let u = a.request.url, ["http", "https"].contains(u.scheme ?? "") { UIApplication.shared.open(u) }
        return nil
    }

    func webView(_ w: WKWebView, requestMediaCapturePermissionFor origin: WKSecurityOrigin, initiatedByFrame f: WKFrameInfo, type: WKMediaCaptureType, decisionHandler done: @escaping (WKPermissionDecision) -> Void) {
        done(origin.host == home.host && type == .microphone ? .grant : .deny)
    }

    func webView(_ w: WKWebView, didFailProvisionalNavigation n: WKNavigation!, withError e: Error) {
        if (e as NSError).code == NSURLErrorCancelled { return }
        w.loadHTMLString("<meta name=viewport content='width=device-width'><body style='margin:0;height:100vh;display:grid;place-content:center;text-align:center;font:17px -apple-system;color:#ffeef4'><h2>Нет интернета</h2><p>«Свои» откроются сами, когда связь появится.</p>", baseURL: nil)
        retry?.invalidate()
        retry = .scheduledTimer(withTimeInterval: 8, repeats: false) { [weak self] _ in self?.web.load(URLRequest(url: home)) }
    }

    func webViewWebContentProcessDidTerminate(_ w: WKWebView) { w.load(URLRequest(url: home)) }

    func userContentController(_ c: WKUserContentController, didReceive m: WKScriptMessage) {
        guard m.frameInfo.isMainFrame, m.frameInfo.securityOrigin.host == home.host, let b = m.body as? [String: Any], let t = b["t"] as? String else { return }
        let id = b["id"] as? String ?? ""
        switch t {
        case "color":
            if let h = b["c"] as? String, h.count == 7, let v = Int(h.dropFirst(), radix: 16) {
                view.backgroundColor = UIColor(red: CGFloat(v >> 16 & 255) / 255, green: CGFloat(v >> 8 & 255) / 255, blue: CGFloat(v & 255) / 255, alpha: 1)
            }
        case "start":
            let ok = CharacterSet(charactersIn: "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789.-_")
            let name = String((b["name"] as? String ?? "svoi").unicodeScalars.filter { ok.contains($0) }).trimmingCharacters(in: CharacterSet(charactersIn: "."))
            let u = FileManager.default.temporaryDirectory.appendingPathComponent(name.isEmpty ? "svoi" : name)
            FileManager.default.createFile(atPath: u.path, contents: nil)
            if let h = try? FileHandle(forWritingTo: u) { files[id] = (u, h) }
        case "chunk":
            if let s = b["data"] as? String, let d = Data(base64Encoded: s) { files[id]?.out.write(d) }
        case "end":
            guard let f = files.removeValue(forKey: id) else { return }
            try? f.out.close()
            let s = UIActivityViewController(activityItems: [f.url], applicationActivities: nil)
            s.popoverPresentationController?.sourceView = view
            s.popoverPresentationController?.sourceRect = CGRect(x: view.bounds.midX, y: view.bounds.maxY - 80, width: 1, height: 1)
            s.completionWithItemsHandler = { _, _, _, _ in try? FileManager.default.removeItem(at: f.url) }
            present(s, animated: true)
        default: break
        }
    }

    #if DEBUG
    // Самопроверка в симуляторе: выполняет сценарий из переменной SVOI_TEST и печатает ответ
    private var tested = false
    func webView(_ w: WKWebView, didFinish n: WKNavigation!) {
        guard !tested, ours(w.url), let js = ProcessInfo.processInfo.environment["SVOI_TEST"] else { return }
        tested = true
        DispatchQueue.main.asyncAfter(deadline: .now() + 3) {
            w.callAsyncJavaScript(js, arguments: [:], in: nil, in: .page) { r in
                switch r { case .success(let v): print("RESULT \(v)"); case .failure(let e): print("RESULT ERROR \(e)") }
                fflush(stdout)
            }
        }
    }
    #endif
}
