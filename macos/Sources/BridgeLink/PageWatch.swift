import BridgeLinkCore
import SwiftUI

/// Recreates one page when its stores change. Other pages are not in this modifier.
struct HomeWatch: ViewModifier {
    @ObservedObject var session: LinkSessionStore
    @ObservedObject var notes: NoteStore
    @ObservedObject var fileArea: FileArea
    @ObservedObject var media: MediaStore
    @ObservedObject var settings: SettingsArea
    @ObservedObject var track: TrackStore
    @ObservedObject var loads: LoadBoard

    func body(content: Content) -> some View {
        content.id(stamp)
    }

    private var stamp: String {
        [
            String(describing: session.phase),
            session.phoneBattery,
            session.addresses,
            session.chosenAddress,
            String(session.listenPort),
            String(notes.lines.count),
            fileArea.fileSending ? "1" : "0",
            fileArea.transfer.detail,
            fileArea.transfer.sizeLine,
            media.nowPlaying,
            media.volumeText,
            settings.macBattery,
            settings.autoBanner,
            track.trackpadAsk ? "1" : "0",
            loads.sentence("files"),
        ].joined(separator: "|")
    }
}

struct NotifyWatch: ViewModifier {
    @ObservedObject var notify: NotifyStore
    @ObservedObject var notes: NoteStore
    @ObservedObject var loads: LoadBoard

    func body(content: Content) -> some View {
        content.id("\(notify.mirrorOn)\(notify.showNotificationText)\(notify.dndSync)\(notify.canReply)\(notes.lines.count)\(notes.searchFocus)\(loads.sentence("notifications"))")
    }
}

struct FileWatch: ViewModifier {
    @ObservedObject var fileArea: FileArea
    @ObservedObject var notes: NoteStore
    @ObservedObject var loads: LoadBoard

    func body(content: Content) -> some View {
        content.id("\(fileArea.fileSending)\(fileArea.transfer.detail)\(notes.lines.count)\(loads.sentence("files"))")
    }
}

struct ClipWatch: ViewModifier {
    @ObservedObject var clips: ClipStore
    @ObservedObject var notify: NotifyStore

    func body(content: Content) -> some View {
        content.id("\(clips.clipboardMode)\(clips.clipHistoryOn)\(clips.pendingClipboard)\(clips.clips.count)\(notify.linksAlways)")
    }
}

struct DeviceWatch: ViewModifier {
    @ObservedObject var session: LinkSessionStore
    @ObservedObject var settings: SettingsArea

    func body(content: Content) -> some View {
        content.id("\(session.pin)\(session.pinLeft)\(session.matchCode)\(session.phoneList.count)\(session.fingerprint)\(session.pairedSummary)\(session.chosenAddress)\(settings.renameDraft.count)")
    }
}

struct SettingsWatch: ViewModifier {
    @ObservedObject var settings: SettingsArea
    @ObservedObject var track: TrackStore
    @ObservedObject var photos: PhotoArea
    @ObservedObject var media: MediaStore

    func body(content: Content) -> some View {
        content.id("\(settings.launchAtLogin)\(settings.autoChoice)\(settings.lockOn)\(track.trackpadOn)\(track.trackpadAsk)\(photos.photosOn)\(settings.callsOn)\(media.nowPlaying)")
    }
}

struct PhotoWatch: ViewModifier {
    @ObservedObject var photos: PhotoArea
    @ObservedObject var grid: PhotoGridModel
    @ObservedObject var loads: LoadBoard

    func body(content: Content) -> some View {
        content.id("\(photos.photosOn)\(photos.phonePhotos.count)\(photos.photoMore)\(grid.shown)\(grid.selected.count)\(loads.sentence("photos"))")
    }
}

struct MessageWatch: ViewModifier {
    @ObservedObject var sms: SmsArea
    @ObservedObject var loads: LoadBoard
    @ObservedObject var board: InboxBoard

    func body(content: Content) -> some View {
        content.id("\(sms.simCount)\(board.messages.count)\(loads.sentence("messages"))")
    }
}

struct SharedWatch: ViewModifier {
    @ObservedObject var fileArea: FileArea

    func body(content: Content) -> some View {
        content.id("\(fileArea.folderOn)\(fileArea.folderPaused)\(fileArea.folderPath)")
    }
}

struct PopoverWatch: ViewModifier {
    @ObservedObject var session: LinkSessionStore
    @ObservedObject var notes: NoteStore
    @ObservedObject var settings: SettingsArea
    @ObservedObject var media: MediaStore

    func body(content: Content) -> some View {
        content.id("\(session.phase)\(session.phoneBattery)\(session.phoneSignal)\(session.phonePause)\(notes.latestNote)\(settings.menuBattery)\(media.nowPlaying)")
    }
}
