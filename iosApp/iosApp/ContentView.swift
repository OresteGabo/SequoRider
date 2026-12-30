import UIKit
import SwiftUI
import Shared
import GoogleSignIn

struct ComposeView: UIViewControllerRepresentable {
    @Binding var appearance: ColorScheme?

    func makeUIViewController(context: Self.Context) -> UIViewController {
        MainViewControllerKt.MainViewController(
            onGoogleSignIn: { complete in
                GoogleSignInPresenter.signIn { result in
                    _ = complete(result)
                }
            },
            onGoogleSignOut: {
                GoogleSignInPresenter.signOut()
            },
            onAppearanceChanged: { preference in
                switch preference {
                case .light: appearance = .light
                case .dark: appearance = .dark
                default: appearance = nil
                }
            }
        )
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Self.Context) {}
}

private enum GoogleSignInPresenter {
    static func signOut() {
        GIDSignIn.sharedInstance.signOut()
    }

    static func signIn(complete: @escaping (any GoogleSignInResult) -> Void) {
        guard let clientID = Bundle.main.object(forInfoDictionaryKey: "GIDClientID") as? String,
              clientID.hasSuffix(".apps.googleusercontent.com") else {
            complete(GoogleSignInResultFailure(reason: GoogleSignInFailureReason.notconfigured))
            return
        }

        let callbackScheme = clientID.split(separator: ".").reversed().joined(separator: ".")
        let urlTypes = Bundle.main.object(forInfoDictionaryKey: "CFBundleURLTypes") as? [[String: Any]] ?? []
        guard urlTypes.contains(where: { ($0["CFBundleURLSchemes"] as? [String])?.contains(callbackScheme) == true }) else {
            complete(GoogleSignInResultFailure(reason: GoogleSignInFailureReason.notconfigured))
            return
        }

        let serverClientID = Bundle.main.object(forInfoDictionaryKey: "GIDServerClientID") as? String
        if let serverClientID, !serverClientID.hasSuffix(".apps.googleusercontent.com") {
            complete(GoogleSignInResultFailure(reason: GoogleSignInFailureReason.notconfigured))
            return
        }

        guard let presenter = topViewController() else {
            complete(GoogleSignInResultFailure(reason: GoogleSignInFailureReason.unavailable))
            return
        }

        GIDSignIn.sharedInstance.configuration = GIDConfiguration(clientID: clientID, serverClientID: serverClientID)
        GIDSignIn.sharedInstance.signIn(withPresenting: presenter) { result, error in
            if let error = error as NSError? {
                if error.domain == kGIDSignInErrorDomain && error.code == GIDSignInError.canceled.rawValue {
                    complete(GoogleSignInResultCancelled.shared)
                } else {
                    complete(GoogleSignInResultFailure(reason: GoogleSignInFailureReason.failed))
                }
                return
            }

            guard let user = result?.user, let idToken = user.idToken?.tokenString, !idToken.isEmpty else {
                complete(GoogleSignInResultFailure(reason: GoogleSignInFailureReason.unavailable))
                return
            }

            complete(
                GoogleSignInResultSuccess(
                    idToken: idToken,
                    email: user.profile?.email,
                    displayName: user.profile?.name
                )
            )
        }
    }

    private static func topViewController() -> UIViewController? {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        let root = scenes
            .flatMap { $0.windows }
            .first { $0.isKeyWindow }?
            .rootViewController
        return topViewController(from: root)
    }

    private static func topViewController(from root: UIViewController?) -> UIViewController? {
        if let navigation = root as? UINavigationController {
            return topViewController(from: navigation.visibleViewController)
        }
        if let tab = root as? UITabBarController {
            return topViewController(from: tab.selectedViewController)
        }
        if let presented = root?.presentedViewController {
            return topViewController(from: presented)
        }
        return root
    }
}

struct ContentView: View {
    @State private var appearance: ColorScheme?

    var body: some View {
        ComposeView(appearance: $appearance)
            .ignoresSafeArea()
            .preferredColorScheme(appearance)
    }
}
