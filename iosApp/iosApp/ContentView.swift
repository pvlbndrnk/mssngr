import SwiftUI
import Shared

struct ContentView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController(
            baseUrl: AppConfig.serverBaseUrl,
            isDebug: AppConfig.isDebug
        )
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

private enum AppConfig {
    static let serverBaseUrl: String = {
        guard let raw = Bundle.main.object(forInfoDictionaryKey: "ServerBaseUrl") as? String,
              let url = URL(string: raw), url.scheme != nil, url.host != nil else {
            fatalError("ServerBaseUrl is missing or invalid in Info.plist")
        }
        return raw
    }()
    
    #if DEBUG
    static let isDebug = true
    #else
    static let isDebug = false
    #endif
}
