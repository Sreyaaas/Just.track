import CommonCrypto
import CryptoKit
import Foundation
import Shared

/// Backup encryption that matches the Android app: PBKDF2 with SHA-256, then AES-256-GCM.
final class AppleBackupCipher: NSObject, BackupCipher {
    func randomBase64(byteCount: Int32) -> String {
        var bytes = [UInt8](repeating: 0, count: Int(byteCount))
        let status = SecRandomCopyBytes(kSecRandomDefault, bytes.count, &bytes)
        precondition(status == errSecSuccess, "No secure random numbers")
        return Data(bytes).base64EncodedString()
    }

    func deriveKeyBase64(password: String, saltBase64: String, iterations: Int32, keyBytes: Int32) -> String {
        let salt = [UInt8](Data(base64Encoded: saltBase64) ?? Data())
        let secret = Array(password.utf8)
        var key = [UInt8](repeating: 0, count: Int(keyBytes))
        let status = secret.withUnsafeBytes { raw in
            CCKeyDerivationPBKDF(
                CCPBKDFAlgorithm(kCCPBKDF2),
                raw.bindMemory(to: CChar.self).baseAddress, secret.count,
                salt, salt.count,
                CCPseudoRandomAlgorithm(kCCPRFHmacAlgSHA256),
                UInt32(iterations),
                &key, key.count
            )
        }
        precondition(status == Int32(kCCSuccess), "Could not derive the backup key")
        return Data(key).base64EncodedString()
    }

    func sealBase64(keyBase64: String, ivBase64: String, plainText: String) -> String {
        do {
            let nonce = try AES.GCM.Nonce(data: Data(base64Encoded: ivBase64) ?? Data())
            let box = try AES.GCM.seal(Data(plainText.utf8), using: key(keyBase64), nonce: nonce)
            return (box.ciphertext + box.tag).base64EncodedString()
        } catch {
            preconditionFailure("Could not encrypt the backup: \(error)")
        }
    }

    func openBase64(keyBase64: String, ivBase64: String, sealedBase64: String) -> String? {
        guard let sealed = Data(base64Encoded: sealedBase64), sealed.count >= 16,
              let iv = Data(base64Encoded: ivBase64),
              let nonce = try? AES.GCM.Nonce(data: iv),
              let box = try? AES.GCM.SealedBox(nonce: nonce, ciphertext: sealed.dropLast(16), tag: sealed.suffix(16)),
              let plain = try? AES.GCM.open(box, using: key(keyBase64))
        else { return nil }
        return String(data: plain, encoding: .utf8)
    }

    private func key(_ base64: String) -> SymmetricKey {
        SymmetricKey(data: Data(base64Encoded: base64) ?? Data())
    }
}

/// The password that locks automatic backups, kept in the keychain.
enum BackupPassword {
    private static let query: [String: Any] = [
        kSecClass as String: kSecClassGenericPassword,
        kSecAttrService as String: "com.justtrack.app.backup",
        kSecAttrAccount as String: "auto-backup",
    ]

    static func read() -> String? {
        var item: CFTypeRef?
        var request = query
        request[kSecReturnData as String] = true
        guard SecItemCopyMatching(request as CFDictionary, &item) == errSecSuccess, let data = item as? Data else { return nil }
        return String(data: data, encoding: .utf8)
    }

    @discardableResult
    static func save(_ password: String?) -> Bool {
        SecItemDelete(query as CFDictionary)
        guard let password, !password.isEmpty else { return true }
        var item = query
        item[kSecValueData as String] = Data(password.utf8)
        item[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        return SecItemAdd(item as CFDictionary, nil) == errSecSuccess
    }
}
