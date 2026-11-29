import UIKit
import WebKit
import UniformTypeIdentifiers
import UserNotifications

/// Only bundled main-frame content receives a bridge. Remote pages open in Safari.
final class TrackerController: UIViewController, WKUIDelegate, WKNavigationDelegate, WKScriptMessageHandler, UIDocumentPickerDelegate, UNUserNotificationCenterDelegate {
    private var web: WKWebView!
    private var index: URL!
    private var recordsURL: URL!
    private var storageError: String?
    private let health = HealthReader()
    private var exportURL: URL?
    override func viewDidLoad() {
        super.viewDidLoad()
        UNUserNotificationCenter.current().delegate = self
        view.backgroundColor = UIColor(red: 0.96, green: 0.97, blue: 0.99, alpha: 1)
        do {
            let dir = try FileManager.default.url(for: .applicationSupportDirectory, in: .userDomainMask, appropriateFor: nil, create: true).appendingPathComponent("FormStrength", isDirectory: true)
            try FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true, attributes: [.protectionKey: FileProtectionType.completeUntilFirstUserAuthentication])
            var excluded = dir
            var values = URLResourceValues(); values.isExcludedFromBackup = true
            try excluded.setResourceValues(values)
            recordsURL = dir.appendingPathComponent("records.json")
        } catch { storageError = "Private storage could not be opened. Restart the app and retry." }
        let content = WKUserContentController()
        content.add(self, name: "native")
        let config = WKWebViewConfiguration(); config.userContentController = content
        config.websiteDataStore = .nonPersistent()
        web = WKWebView(frame: .zero, configuration: config)
        web.uiDelegate = self; web.navigationDelegate = self
        web.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(web)
        NSLayoutConstraint.activate([
            web.topAnchor.constraint(equalTo: view.safeAreaLayoutGuide.topAnchor),
            web.bottomAnchor.constraint(equalTo: view.safeAreaLayoutGuide.bottomAnchor),
            web.leadingAnchor.constraint(equalTo: view.leadingAnchor), web.trailingAnchor.constraint(equalTo: view.trailingAnchor)
        ])
        guard let asset = Bundle.main.url(forResource: "index", withExtension: "html", subdirectory: "Web") else {
            show("App resources are missing. Reinstall this build."); return
        }
        index = asset
        web.loadFileURL(asset, allowingReadAccessTo: asset.deletingLastPathComponent())
        NotificationCenter.default.addObserver(self, selector: #selector(resume), name: UIApplication.didBecomeActiveNotification, object: nil)
        NotificationCenter.default.addObserver(self, selector: #selector(background), name: UIApplication.willResignActiveNotification, object: nil)
    }
    @objc private func resume() { web?.evaluateJavaScript("window.onNativeResume?.()", completionHandler: nil) }
    @objc private func background() { web?.evaluateJavaScript("document.dispatchEvent(new Event('nativepause'))", completionHandler: nil) }
    private func trusted(_ frame: WKFrameInfo) -> Bool { frame.isMainFrame && frame.request.url?.standardizedFileURL.path == index?.standardizedFileURL.path }
    func webView(_ webView: WKWebView, decidePolicyFor action: WKNavigationAction, decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
        guard let url = action.request.url else { decisionHandler(.cancel); return }
        if url.isFileURL && url.standardizedFileURL.path == index?.standardizedFileURL.path { decisionHandler(.allow); return }
        if action.navigationType == .linkActivated && ["https", "http"].contains(url.scheme ?? "") { UIApplication.shared.open(url) }
        decisionHandler(.cancel)
    }
    func webView(_ webView: WKWebView, createWebViewWith configuration: WKWebViewConfiguration, for action: WKNavigationAction, windowFeatures: WKWindowFeatures) -> WKWebView? {
        if let url = action.request.url, ["https", "http"].contains(url.scheme ?? "") { UIApplication.shared.open(url) }; return nil
    }
    #if DEBUG
    func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
        guard ProcessInfo.processInfo.environment["FS_SMOKE_TEST"] == "1" else { return }
        let script = """
        for(let i=0;i<100&&!window.__iosLoaded;i++){
          if(typeof logsLoaded!=='undefined'&&logsLoaded&&foodLoaded&&profileLoaded){window.__iosLoaded=true;break;}
          await new Promise(r=>setTimeout(r,100));
        }
        if(!window.__iosLoaded)throw Error(document.getElementById('loadErrorText').textContent||'App did not load');
        if(document.querySelectorAll('.feature-tile').length!==9)throw Error('Missing Home tools');
        const d='2000-01-01';
        await request('/api/logs','PUT',{day:d,waterMl:250});
        await request('/api/logs','PATCH',{day:d,waterDelta:250,toggle:'sugarFree'});
        const log=(await request('/api/logs')).logs.find(e=>e.day===d);
        if(log.waterMl!==500||!log.sugarFree)throw Error('Native persistence failed');
        await request('/api/logs','DELETE',{day:d});
        if(!document.getElementById('captureMeal').disabled)throw Error('Unavailable camera enabled');
        return 'passed: bundled WebKit launch, Home tools, native protected record CRUD and disabled camera';
        """
        webView.callAsyncJavaScript(script, arguments: [:], in: nil, in: .page) { result in
            let text: String
            switch result { case .success(let value): text = "PASS: \(value)"; case .failure(let error): text = "FAIL: \(error)" }
            let output = FileManager.default.temporaryDirectory.appendingPathComponent("ios-smoke.txt")
            try? Data(text.utf8).write(to: output)
        }
    }
    #endif
    func webViewWebContentProcessDidTerminate(_ webView: WKWebView) {
        guard let index = index else { return }
        webView.loadFileURL(index, allowingReadAccessTo: index.deletingLastPathComponent())
    }
    private func json(_ object: Any) -> String { (try? String(data: JSONSerialization.data(withJSONObject: object), encoding: .utf8)) ?? "{}" }
    private func error(_ text: String) -> String { json(["error": text]) }
    func webView(_ webView: WKWebView, runJavaScriptTextInputPanelWithPrompt prompt: String, defaultText: String?, initiatedByFrame frame: WKFrameInfo, completionHandler: @escaping (String?) -> Void) {
        guard trusted(frame), prompt == "form-strength", let data = defaultText?.data(using: .utf8), data.count <= 50 * 1024 * 1024,
              let d = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any], let op = d["op"] as? String else { completionHandler(error("Untrusted request.")); return }
        do {
            switch op {
            case "read":
                if let message = storageError { completionHandler(error(message)); return }
                if !FileManager.default.fileExists(atPath: recordsURL.path) { completionHandler(json(["value": ""])); return }
                let raw = try Data(contentsOf: recordsURL)
                guard raw.count <= 50 * 1024 * 1024, let value = String(data: raw, encoding: .utf8) else { completionHandler(error("Local records are too large or damaged.")); return }
                completionHandler(json(["value": value]))
            case "write":
                if let message = storageError { completionHandler(error(message)); return }
                guard let value = d["value"] as? String, let raw = value.data(using: .utf8), raw.count <= 50 * 1024 * 1024,
                      (try JSONSerialization.jsonObject(with: raw)) is [String: Any] else { completionHandler(error("Invalid local records.")); return }
                try raw.write(to: recordsURL, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
                completionHandler(json(["ok": true]))
            case "status": completionHandler(json(["platform": "ios", "aiConfigured": false, "health": health.status()]))
            case "reminderStatus": completionHandler(json(reminderStatus()))
            case "checkinSchedule": completionHandler(UserDefaults.standard.string(forKey: "checkinSchedule") ?? "{}")
            case "destination":
                let destination = UserDefaults.standard.string(forKey: "checkinDestination") ?? ""
                UserDefaults.standard.removeObject(forKey: "checkinDestination")
                completionHandler(json(["value": destination]))
            default: completionHandler(error("Unknown operation."))
            }
        } catch { completionHandler(self.error("Local records could not be read or saved. Free space or unlock the phone, then retry.")) }
    }
    func webView(_ webView: WKWebView, runJavaScriptAlertPanelWithMessage message: String, initiatedByFrame frame: WKFrameInfo, completionHandler: @escaping () -> Void) {
        guard trusted(frame) else { completionHandler(); return }
        let alert = UIAlertController(title: "Form & Strength", message: message, preferredStyle: .alert)
        alert.addAction(UIAlertAction(title: "OK", style: .default) { _ in completionHandler() }); present(alert, animated: true)
    }
    func webView(_ webView: WKWebView, runJavaScriptConfirmPanelWithMessage message: String, initiatedByFrame frame: WKFrameInfo, completionHandler: @escaping (Bool) -> Void) {
        guard trusted(frame) else { completionHandler(false); return }
        let alert = UIAlertController(title: "Form & Strength", message: message, preferredStyle: .alert)
        alert.addAction(UIAlertAction(title: "Cancel", style: .cancel) { _ in completionHandler(false) })
        alert.addAction(UIAlertAction(title: "Continue", style: .default) { _ in completionHandler(true) }); present(alert, animated: true)
    }
    func userContentController(_ controller: WKUserContentController, didReceive message: WKScriptMessage) {
        guard trusted(message.frameInfo), let d = message.body as? [String: Any], let op = d["op"] as? String else { return }
        switch op {
        case "export":
            guard let value = d["value"] as? String, value.utf8.count <= 5 * 1024 * 1024 else { show("Backup exceeds 5 MB."); return }
            do {
                let url = FileManager.default.temporaryDirectory.appendingPathComponent("Form-Strength-\(UUID().uuidString).json")
                try Data(value.utf8).write(to: url, options: [.atomic, .completeFileProtection])
                exportURL = url
                let sheet = UIActivityViewController(activityItems: [url], applicationActivities: nil)
                sheet.popoverPresentationController?.sourceView = view
                sheet.popoverPresentationController?.sourceRect = CGRect(x: view.bounds.midX, y: view.bounds.midY, width: 1, height: 1)
                sheet.completionWithItemsHandler = { [weak self] _, _, _, _ in try? FileManager.default.removeItem(at: url); self?.exportURL = nil }
                present(sheet, animated: true)
            } catch { show("Backup could not be created.") }
        case "import":
            let picker = UIDocumentPickerViewController(forOpeningContentTypes: [.json], asCopy: true)
            picker.delegate = self; present(picker, animated: true)
        case "connectHealth": health.connect { [weak self] error in if let error = error { self?.show(error) }; self?.emit("onConnectionChanged", [:]) }
        case "healthSettings": show("Open the Health app → your profile → Apps → Form & Strength to review read access. iOS does not tell apps which read permissions you declined.")
        case "readHealth":
            guard let day = d["day"] as? String, let id = d["id"] as? String, id.count <= 80 else { return }
            health.read(day: day) { [weak self] result in var out = result; out["requestId"] = id; self?.emit("onHealthResult", out) }
        case "reminders": configureReminders(d)
        case "configureCheckins": configureCheckins(d)
        default: break
        }
    }
    func documentPicker(_ controller: UIDocumentPickerViewController, didPickDocumentsAt urls: [URL]) {
        guard let url = urls.first else { return }
        let accessed = url.startAccessingSecurityScopedResource(); defer { if accessed { url.stopAccessingSecurityScopedResource() } }
        do {
            let size = try url.resourceValues(forKeys: [.fileSizeKey]).fileSize ?? 0
            guard size <= 5 * 1024 * 1024 else { show("Backup exceeds 5 MB."); return }
            let raw = try Data(contentsOf: url)
            guard raw.count <= 5 * 1024 * 1024, let text = String(data: raw, encoding: .utf8) else { show("Choose a UTF-8 JSON backup under 5 MB."); return }
            emit("onIOSImport", ["value": text])
        } catch { show("Backup could not be opened. No records were changed.") }
    }
    private func emit(_ name: String, _ value: [String: Any]) {
        DispatchQueue.main.async { [weak self] in self?.web?.evaluateJavaScript("window.\(name)?.(\(self?.json(value) ?? "{}"))", completionHandler: nil) }
    }
    private func show(_ text: String) {
        let alert = UIAlertController(title: "Form & Strength", message: text, preferredStyle: .alert)
        alert.addAction(UIAlertAction(title: "OK", style: .default)); present(alert, animated: true)
    }
    private func reminderStatus() -> [String: Any] {
        ["water": UserDefaults.standard.bool(forKey: "water"), "walk": UserDefaults.standard.bool(forKey: "walk"), "windup": UserDefaults.standard.bool(forKey: "windup"), "supported": true, "permissionGranted": true]
    }
    private func configureReminders(_ d: [String: Any]) {
        let center = UNUserNotificationCenter.current()
        center.requestAuthorization(options: [.alert, .sound]) { [weak self] granted, _ in
            DispatchQueue.main.async {
                guard let self = self else { return }
                let choices: [(String, [Int], String)] = [("water", [10, 13, 16, 19], "A water check-in"), ("walk", [17], "Time for comfortable movement"), ("windup", [21], "A moment to wind down")]
                center.removePendingNotificationRequests(withIdentifiers: choices.flatMap { key, hours, _ in hours.map { "\(key)-\($0)" } })
                for (key, hours, title) in choices {
                    let enabled = granted && (d[key] as? Bool == true)
                    UserDefaults.standard.set(enabled, forKey: key)
                    if enabled { for hour in hours {
                        let content = UNMutableNotificationContent(); content.title = title; content.body = "Open Form & Strength when you’re ready."; content.sound = .default
                        let trigger = UNCalendarNotificationTrigger(dateMatching: DateComponents(hour: hour, minute: 0), repeats: true)
                        center.add(UNNotificationRequest(identifier: "\(key)-\(hour)", content: content, trigger: trigger)) { error in
                            if error != nil { self.emit("onNativeStatus", ["message": "A reminder could not be scheduled. Check notification settings and retry."]) }
                        }
                    } }
                }
                var status = self.reminderStatus(); status["permissionGranted"] = granted
                self.emit("onReminderSettings", status)
                self.emit("onNativeStatus", ["message": granted ? "Reminder settings saved on this iPhone." : "Allow notifications in iPhone Settings to enable reminders."])
            }
        }
    }

    private func configureCheckins(_ d: [String: Any]) {
        guard let value = d["value"] as? String, value.utf8.count <= 1000,
              let raw = value.data(using: .utf8), let config = (try? JSONSerialization.jsonObject(with: raw)) as? [String: [String: Any]] else {
            emit("onCheckinSchedule", ["error": "Invalid schedule."]); return
        }
        for slot in ["morning", "evening", "night"] {
            guard let row = config[slot], row["enabled"] is Bool, let time = row["time"] as? String,
                  time.range(of: "^(?:[01][0-9]|2[0-3]):[0-5][0-9]$", options: .regularExpression) != nil else {
                emit("onCheckinSchedule", ["error": "Choose valid local times."]); return
            }
        }
        let center = UNUserNotificationCenter.current()
        if !["morning", "evening", "night"].contains(where: { config[$0]?["enabled"] as? Bool == true }) {
            UserDefaults.standard.set(value, forKey: "checkinSchedule")
            center.removePendingNotificationRequests(withIdentifiers: ["morning", "evening", "night"].flatMap { ["checkin_" + $0, "checkin_" + $0 + "_snooze"] })
            emit("onCheckinSchedule", ["message": "Daily check-in notifications are off."]); return
        }
        center.requestAuthorization(options: [.alert, .sound]) { [weak self] granted, _ in
            guard let self = self else { return }
            UserDefaults.standard.set(value, forKey: "checkinSchedule")
            center.setNotificationCategories([UNNotificationCategory(identifier: "FS_CHECKIN", actions: [UNNotificationAction(identifier: "FS_SNOOZE", title: "Snooze 15 min", options: [])], intentIdentifiers: [])])
            for slot in ["morning", "evening", "night"] {
                let id = "checkin_" + slot
                center.removePendingNotificationRequests(withIdentifiers: [id, id + "_snooze"])
                guard granted, let row = config[slot], row["enabled"] as? Bool == true, let time = row["time"] as? String else { continue }
                let parts = time.split(separator: ":").compactMap { Int($0) }
                let content = UNMutableNotificationContent(); content.title = slot.capitalized + " check-in"; content.body = "Review today’s habits and measurements when it suits you."; content.sound = .default; content.categoryIdentifier = "FS_CHECKIN"; content.userInfo = ["checkin": true]
                center.add(UNNotificationRequest(identifier: id, content: content, trigger: UNCalendarNotificationTrigger(dateMatching: DateComponents(hour: parts[0], minute: parts[1]), repeats: true))) { error in
                    if error != nil { self.emit("onCheckinSchedule", ["error": "A check-in could not be scheduled. Retry in Reminders."]) }
                }
            }
            self.emit("onCheckinSchedule", ["message": granted ? "Check-in times saved on this iPhone." : "Times saved. Allow notifications in iPhone Settings to enable delivery."])
        }
    }
    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse, withCompletionHandler completionHandler: @escaping () -> Void) {
        guard response.notification.request.content.userInfo["checkin"] as? Bool == true else { completionHandler(); return }
        if response.actionIdentifier == "FS_SNOOZE" {
            let content = response.notification.request.content.mutableCopy() as! UNMutableNotificationContent
            center.add(UNNotificationRequest(identifier: response.notification.request.identifier + "_snooze", content: content, trigger: UNTimeIntervalNotificationTrigger(timeInterval: 900, repeats: false)))
        } else {
            UserDefaults.standard.set("checkin", forKey: "checkinDestination")
            DispatchQueue.main.async { [weak self] in self?.resume() }
        }
        completionHandler()
    }
}
