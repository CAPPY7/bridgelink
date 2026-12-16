import BridgeLinkCore
import SwiftUI

/// Redraws one page when its stores change. Other pages are not watched here.
///
/// 1.1.8: this used `.id(stamp)`, which threw the page away and built a new one on every change.
/// A new activity line, a battery update, or the song title reset the scroll to the top and dropped
/// clicks that landed during the rebuild. Now the page keeps its identity: the wrapper's body runs
/// again and the stamp goes down the environment so views that read LinkModel directly redraw too.
struct PageStampKey: EnvironmentKey {
    static let defaultValue = ""
}

extension EnvironmentValues {
    var pageStamp: String {
        get { self[PageStampKey.self] }
        set { self[PageStampKey.self] = newValue }
    }
}
struct HomeWatch<Page: View>: View {
    @ObservedObject var session: LinkSessionStore
    @ObservedObject var notes: NoteStore
    @ObservedObject var fileArea: FileArea
    @ObservedObject var media: MediaStore
    @ObservedObject var settings: SettingsArea
    @ObservedObject var track: TrackStore
    @ObservedObject var loads: LoadBoard

    @ViewBuilder let page: () -> Page

    var body: some View {
        page().environment(\.pageStamp, stamp)
    }

    private var stamp: String {
        [
            String(describing: session.phase),
            session.phoneBattery,
            String(session.phoneList.count),
            session.addresses,
            session.chosenAddress,
            String(session.listenPort),
            String(notes.lines.count),
            notes.shown.first ?? notes.lines.first ?? "",
            fileArea.fileSending ? "1" : "0",
            fileArea.transfer.detail,
            fileArea.transfer.sizeLine,
            fileArea.receiveId,
            fileArea.receive.detail,
            media.nowPlaying,
            media.volumeText,
            settings.macBattery,
            settings.autoBanner,
            track.trackpadAsk ? "1" : "0",
            loads.sentence("files"),
        ].joined(separator: "|")
    }
}

struct NotifyWatch<Page: View>: View {
    @ObservedObject var notify: NotifyStore
    @ObservedObject var notes: NoteStore
    @ObservedObject var loads: LoadBoard

    @ViewBuilder let page: () -> Page

    var body: some View {
        page().environment(\.pageStamp, "\(notify.mirrorOn)\(notify.showNotificationText)\(notify.dndSync)\(notify.canReply)\(notes.lines.count)\(notes.shown.first ?? "")\(notes.searchFocus)\(loads.sentence("notifications"))")
    }
}

struct FileWatch<Page: View>: View {
    @ObservedObject var fileArea: FileArea
    @ObservedObject var notes: NoteStore
    @ObservedObject var loads: LoadBoard

    @ViewBuilder let page: () -> Page

    var body: some View {
        page().environment(\.pageStamp, "\(fileArea.fileSending)\(fileArea.transfer.detail)\(fileArea.receiveId)\(fileArea.receive.detail)\(notes.lines.count)\(notes.shown.first ?? "")\(loads.sentence("files"))")
    }
}

struct ClipWatch<Page: View>: View {
    @ObservedObject var clips: ClipStore
    @ObservedObject var notify: NotifyStore
    @ObservedObject var notes: NoteStore

    @ViewBuilder let page: () -> Page

    var body: some View {
        page().environment(\.pageStamp, "\(clips.clipboardMode)\(clips.clipHistoryOn)\(clips.pendingClipboard)\(clips.clips.count)\(notify.linksAlways)\(notes.pendingLink)\(notes.searchFocus)")
    }
}

struct DeviceWatch<Page: View>: View {
    @ObservedObject var session: LinkSessionStore
    @ObservedObject var settings: SettingsArea

    @ViewBuilder let page: () -> Page

    var body: some View {
        page().environment(\.pageStamp, deviceStamp(session, settings))
    }
}

/// Everything the Shared folder page shows, plus the link phase (1.3.4: the phase was missing).
@MainActor
func sharedStamp(_ fileArea: FileArea, _ session: LinkSessionStore) -> String {
    [String(fileArea.folderOn), String(fileArea.folderPaused), fileArea.folderPath, String(describing: session.phase)]
        .joined(separator: "|")
}

/// Everything the Devices page shows. Before 1.3.4 the link phase and the phone battery were missing,
/// so the card could keep "Connected" or an old battery after the phone dropped.
@MainActor
func deviceStamp(_ session: LinkSessionStore, _ settings: SettingsArea) -> String {
    [
        String(describing: session.phase),
        session.phoneBattery,
        String(session.pairingOpen),
        session.pin,
        String(session.pinLeft),
        session.matchCode,
        session.phoneList.map { $0.id + ":" + $0.name }.joined(separator: ","),
        session.fingerprint,
        session.chosenAddress,
        String(session.addressChoices.count),
        String(session.listenPort),
        String(settings.renameDraft.count),
    ].joined(separator: "|")
}

struct SettingsWatch<Page: View>: View {
    @ObservedObject var settings: SettingsArea
    @ObservedObject var track: TrackStore
    @ObservedObject var photos: PhotoArea
    @ObservedObject var media: MediaStore

    @ViewBuilder let page: () -> Page

    var body: some View {
        page().environment(\.pageStamp, "\(settings.launchAtLogin)\(settings.autoChoice)\(settings.lockOn)\(track.trackpadOn)\(track.trackpadAsk)\(photos.photosOn)\(settings.callsOn)\(media.nowPlaying)")
    }
}

/// Everything the Photos page shows. Round feedback2: the stamp had only the photo count, so a
/// thumbnail that arrived later did not redraw its tile. The tiles stayed empty until a click
/// changed the selection. The number of tiles with a picture is part of the stamp now.
@MainActor
func photoStamp(_ photos: PhotoArea, _ grid: PhotoGridModel, _ loads: LoadBoard) -> String {
    let pictures = photos.phonePhotos.reduce(0) { $0 + ($1.thumb == nil ? 0 : 1) }
    return [
        String(photos.photosOn),
        String(photos.phoneSaysOff),
        String(photos.phonePhotos.count),
        String(pictures),
        String(photos.photoMore),
        String(grid.shown),
        String(grid.selected.count),
        loads.sentence("photos"),
    ].joined(separator: "|")
}

struct PhotoWatch<Page: View>: View {
    @ObservedObject var photos: PhotoArea
    @ObservedObject var grid: PhotoGridModel
    @ObservedObject var loads: LoadBoard

    @ViewBuilder let page: () -> Page

    var body: some View {
        page().environment(\.pageStamp, photoStamp(photos, grid, loads))
    }
}

struct MessageWatch<Page: View>: View {
    @ObservedObject var sms: SmsArea
    @ObservedObject var loads: LoadBoard
    @ObservedObject var board: InboxBoard

    @ViewBuilder let page: () -> Page

    var body: some View {
        page().environment(\.pageStamp, "\(sms.simCount)\(board.messages.count)\(loads.sentence("messages"))")
    }
}

struct SharedWatch<Page: View>: View {
    @ObservedObject var fileArea: FileArea
    @ObservedObject var session: LinkSessionStore

    @ViewBuilder let page: () -> Page

    var body: some View {
        page().environment(\.pageStamp, sharedStamp(fileArea, session))
    }
}

struct PopoverWatch<Page: View>: View {
    @ObservedObject var session: LinkSessionStore
    @ObservedObject var notes: NoteStore
    @ObservedObject var settings: SettingsArea
    @ObservedObject var media: MediaStore
    @ObservedObject var fileArea: FileArea

    @ViewBuilder let page: () -> Page

    var body: some View {
        page().environment(\.pageStamp, popoverStamp(session, notes, settings, media, fileArea))
    }
}

/// Everything the menu-bar panel shows. Round feedback2 added the Recent rows and the transfer
/// card, so the panel no longer shows an old Recent list or a finished send.
@MainActor
func popoverStamp(_ session: LinkSessionStore, _ notes: NoteStore, _ settings: SettingsArea, _ media: MediaStore, _ fileArea: FileArea) -> String {
    [
        String(describing: session.phase),
        String(session.phoneList.count),
        session.phoneBattery,
        session.phoneSignal,
        String(session.phonePause),
        notes.latestNote,
        notes.shown.prefix(PopoverFit.recentRows).joined(separator: "/"),
        String(settings.menuBattery),
        media.nowPlaying,
        media.volumeText,
        String(fileArea.fileSending),
        fileArea.transfer.detail,
        fileArea.receiveId,
        fileArea.receive.detail,
    ].joined(separator: "|")
}
