import CryptoKit
import Foundation
import Security

/// Clipboard history stays off until the switch is on. The file is sealed with a keychain key.
public enum ClipHistory {
    public static func shouldWrite(_ on: Bool, _ text: String) -> Bool {
        on && !text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
    }

    public static func seal(_ plain: Data, _ key: Data) -> Data? {
        guard key.count == 32 else { return nil }
        do {
            let box = try AES.GCM.seal(plain, using: SymmetricKey(data: key))
            var out = Data()
            out.append(box.nonce.withUnsafeBytes { Data($0) })
            out.append(box.ciphertext)
            out.append(box.tag)
            return out
        } catch {
            return nil
        }
    }

    public static func open(_ sealed: Data, _ key: Data) -> Data? {
        guard key.count == 32, sealed.count > 12 + 16 else { return nil }
        do {
            let nonce = sealed.prefix(12)
            let tag = sealed.suffix(16)
            let cipher = sealed.dropFirst(12).dropLast(16)
            let box = try AES.GCM.SealedBox(nonce: AES.GCM.Nonce(data: nonce), ciphertext: cipher, tag: tag)
            return try AES.GCM.open(box, using: SymmetricKey(data: key))
        } catch {
            return nil
        }
    }

    public static func key() -> Data? {
        if let saved = read() { return saved }
        var made = Data(count: 32)
        let status = made.withUnsafeMutableBytes { SecRandomCopyBytes(kSecRandomDefault, 32, $0.baseAddress!) }
        guard status == errSecSuccess else { return nil }
        write(made)
        return read()
    }

    private static let service = "app.bridgelink.mac"
    private static let account = "clip-history"

    private static func read() -> Data? {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
            kSecReturnData as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne,
        ]
        var item: CFTypeRef?
        guard SecItemCopyMatching(query as CFDictionary, &item) == errSecSuccess else { return nil }
        return item as? Data
    }

    private static func write(_ data: Data) {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
        ]
        SecItemDelete(query as CFDictionary)
        var add = query
        add[kSecValueData as String] = data
        add[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlock
        SecItemAdd(add as CFDictionary, nil)
    }

    /// Sealed blobs are nonce(12)+cipher+tag(16) and are not valid UTF-8 text. Plaintext history is UTF-8.
    public static func isSealed(_ data: Data) -> Bool {
        guard data.count > 28 else { return false }
        return String(data: data, encoding: .utf8) == nil
    }

    /// Returns the new marker value (true once this 1.1.2 cleanup has run, or if we deleted because history is off).
    public static func startupCleanup(fileURL: URL, historyOn: Bool, markerSet: Bool) -> Bool {
        let fm = FileManager.default
        if !historyOn {
            try? fm.removeItem(at: fileURL)
            return true
        }
        if markerSet { return true }
        if fm.fileExists(atPath: fileURL.path) {
            if let data = try? Data(contentsOf: fileURL), !isSealed(data) {
                try? fm.removeItem(at: fileURL)
            }
        }
        return true
    }
}
