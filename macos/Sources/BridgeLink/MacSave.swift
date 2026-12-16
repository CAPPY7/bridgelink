import AppKit
import BridgeLinkCore
import Foundation

/// Round feedback2: "always ask me where to save". A file from the phone still lands safely in
/// Downloads/BridgeLink first (checked with its SHA-256), and a save panel opens as soon as it starts
/// arriving. When both the answer and the file are there, the file moves to the chosen place.
/// Cancel keeps it in Downloads/BridgeLink.
extension LinkModel {
    func askSaveLocation(id: String, name: String) {
        let pick: (String, String, @escaping (URL?) -> Void) -> Void
        if let custom = pickSavePlace {
            pick = custom
        } else if ProcessInfo.processInfo.environment["BRIDGELINK_SHOTS"] != nil || !runningAsApp() {
            // Screenshot and test runs have no one to answer a panel.
            return
        } else {
            pick = { [weak self] id, name, done in self?.showSavePanel(id: id, name: name, done: done) }
        }
        saveChoice.ask(id)
        pick(id, name) { [weak self] place in
            Task { @MainActor in self?.answerSave(id: id, name: name, place: place) }
        }
    }

    private func showSavePanel(id: String, name: String, done: @escaping (URL?) -> Void) {
        let panel = NSSavePanel()
        panel.title = "Save the file from your phone"
        panel.message = "Choose where to save \(name). It keeps arriving while you choose."
        panel.prompt = "Save"
        panel.nameFieldStringValue = name
        panel.canCreateDirectories = true
        panel.directoryURL = files.saveFolder()
        savePanels[id] = panel
        NSApp.activate(ignoringOtherApps: true)
        panel.begin { [weak self] response in
            let place = response == .OK ? panel.url : nil
            Task { @MainActor in self?.savePanels[id] = nil }
            done(place)
        }
    }

    func answerSave(id: String, name: String, place: URL?) {
        applySave(saveChoice.picked(id, place), name: name, savedLine: nil)
    }

    /// file_end saved the file. `line` is the usual "Saved x in Downloads/BridgeLink · size" line.
    func placeReceived(id: String, url: URL, line: String, opened: Bool) {
        if opened {
            // Open scans automatically already opened it from Downloads/BridgeLink. It stays there.
            dropSaveQuestion(id: id)
            applySave(.keep(url), name: url.lastPathComponent, savedLine: line, opened: true)
            return
        }
        let outcome = saveChoice.arrived(id, url)
        if outcome == .wait {
            toast.show("Received \(url.lastPathComponent). Choose where to save it.")
            return
        }
        applySave(outcome, name: url.lastPathComponent, savedLine: line)
    }

    /// The file was cancelled or failed: close its question.
    func dropSaveQuestion(id: String) {
        saveChoice.drop(id)
        if let panel = savePanels.removeValue(forKey: id) { panel.cancel(nil) }
    }

    func applySave(_ outcome: SaveChoice.Outcome, name: String, savedLine: String?, opened: Bool = false) {
        switch outcome {
        case .move(let from, let to):
            do {
                let manager = FileManager.default
                if from.standardizedFileURL != to.standardizedFileURL {
                    // The save panel already asked before replacing a file with the same name.
                    if manager.fileExists(atPath: to.path) { try manager.removeItem(at: to) }
                    try manager.moveItem(at: from, to: to)
                }
                let line = ButtonWords.saved(to.lastPathComponent, folder: to.deletingLastPathComponent().lastPathComponent)
                note(line)
                toast.show(line)
                notifySaved(to.lastPathComponent, to, opened: false)
            } catch {
                let line = "Could not move \(name). It is in Downloads/BridgeLink."
                note(line)
                toast.show(line)
                notifySaved(from.lastPathComponent, from, opened: false)
            }
        case .keep(let url):
            let line = savedLine ?? "Saved \(url.lastPathComponent) in Downloads/BridgeLink"
            note(line)
            toast.show("Saved \(url.lastPathComponent) in Downloads/BridgeLink")
            notifySaved(url.lastPathComponent, url, opened: opened)
        case .wait, .none:
            break
        }
    }
}

extension LinkModel {
    /// A button's answer: one History line and the same words in the pop-up (round feedback2).
    func tell(_ line: String) {
        note(line)
        toast.show(line)
    }
}

/// True only inside BridgeLink.app. swift test runs inside xctest, which has no app bundle
/// for the notification center or save windows.
func runningAsApp() -> Bool {
    Bundle.main.bundleURL.pathExtension == "app"
}
