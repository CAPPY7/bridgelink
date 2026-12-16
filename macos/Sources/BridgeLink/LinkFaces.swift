import BridgeLinkCore
import Foundation

/// Forwards the old names onto the area stores. Views observe the stores, not this object.
extension LinkModel {
    var pin: String {
        get { session.pin }
        set { session.pin = newValue }
    }
    var pinLeft: Int {
        get { session.pinLeft }
        set { session.pinLeft = newValue }
    }
    var pairingOpen: Bool {
        get { session.pairingOpen }
        set { session.pairingOpen = newValue }
    }
    var matchCode: String {
        get { session.matchCode }
        set { session.matchCode = newValue }
    }
    var phase: Phase {
        get { session.phase }
        set { session.phase = newValue }
    }
    var addresses: String {
        get { session.addresses }
        set { session.addresses = newValue }
    }
    var addressChoices: [String] {
        get { session.addressChoices }
        set { session.addressChoices = newValue }
    }
    var chosenAddress: String {
        get { session.chosenAddress }
        set { session.chosenAddress = newValue }
    }
    var listenPort: UInt16 {
        get { session.listenPort }
        set { session.listenPort = newValue }
    }
    var pairedSummary: String {
        get { session.pairedSummary }
        set { session.pairedSummary = newValue }
    }
    var fingerprint: String {
        get { session.fingerprint }
        set { session.fingerprint = newValue }
    }
    var phoneList: [PairedDevice] {
        get { session.phoneList }
        set { session.phoneList = newValue }
    }
    var phoneBattery: String {
        get { session.phoneBattery }
        set { session.phoneBattery = newValue }
    }
    var phoneSignal: String {
        get { session.phoneSignal }
        set { session.phoneSignal = newValue }
    }
    var phonePause: Bool {
        get { session.phonePause }
        set { session.phonePause = newValue }
    }
    var draft: String {
        get { notes.draft }
        set { notes.draft = newValue }
    }
    var lines: [String] {
        get { notes.lines }
        set { notes.lines = newValue }
    }
    var activity: [HistoryFile.Entry] {
        get { notes.activity }
        set { notes.activity = newValue }
    }
    var shown: [String] {
        get { notes.shown }
        set { notes.shown = newValue }
    }
    var latestNote: String {
        get { notes.latestNote }
        set { notes.latestNote = newValue }
    }
    var pendingLink: String {
        get { notes.pendingLink }
        set { notes.pendingLink = newValue }
    }
    var linkDraft: String {
        get { notes.linkDraft }
        set { notes.linkDraft = newValue }
    }
    var searchFocus: Bool {
        get { notes.searchFocus }
        set { notes.searchFocus = newValue }
    }
    var mirrorOn: Bool {
        get { notify.mirrorOn }
        set { notify.mirrorOn = newValue }
    }
    var showNotificationText: Bool {
        get { notify.showNotificationText }
        set { notify.showNotificationText = newValue }
    }
    var linksAlways: Bool {
        get { notify.linksAlways }
        set { notify.linksAlways = newValue }
    }
    var dndSync: Bool {
        get { notify.dndSync }
        set { notify.dndSync = newValue }
    }
    var phoneQuiet: Bool {
        get { notify.phoneQuiet }
        set { notify.phoneQuiet = newValue }
    }
    var lastNotifyKey: String {
        get { notify.lastNotifyKey }
        set { notify.lastNotifyKey = newValue }
    }
    var canReply: Bool {
        get { notify.canReply }
        set { notify.canReply = newValue }
    }
    var replyDraft: String {
        get { notify.replyDraft }
        set { notify.replyDraft = newValue }
    }
    var nowPlaying: String {
        get { media.nowPlaying }
        set { media.nowPlaying = newValue }
    }
    var nowArt: String {
        get { media.nowArt }
        set { media.nowArt = newValue }
    }
    var volumeText: String {
        get { media.volumeText }
        set { media.volumeText = newValue }
    }
    var clipboardMode: String {
        get { clipsArea.clipboardMode }
        set { clipsArea.clipboardMode = newValue }
    }
    var clipHistoryOn: Bool {
        get { clipsArea.clipHistoryOn }
        set { clipsArea.clipHistoryOn = newValue }
    }
    var pendingClipboard: String {
        get { clipsArea.pendingClipboard }
        set { clipsArea.pendingClipboard = newValue }
    }
    var clips: [StageFour.Clip] {
        get { clipsArea.clips }
        set { clipsArea.clips = newValue }
    }
    var clipQuery: String {
        get { clipsArea.clipQuery }
        set { clipsArea.clipQuery = newValue }
    }
    var photosOn: Bool {
        get { photos.photosOn }
        set { photos.photosOn = newValue }
    }
    var phonePhotos: [PhonePhoto] {
        get { photos.phonePhotos }
        set { photos.phonePhotos = newValue }
    }
    var photoMore: Bool {
        get { photos.photoMore }
        set { photos.photoMore = newValue }
    }
    var photoPicked: Set<String> {
        get { photos.photoPicked }
        set { photos.photoPicked = newValue }
    }
    var trackpadOn: Bool {
        get { track.trackpadOn }
        set { track.trackpadOn = newValue }
    }
    var trackpadAsk: Bool {
        get { track.trackpadAsk }
        set { track.trackpadAsk = newValue }
    }
    var trackpadPaused: Bool {
        get { track.trackpadPaused }
        set { track.trackpadPaused = newValue }
    }
    var accessTrusted: Bool {
        get { track.accessTrusted }
        set { track.accessTrusted = newValue }
    }
    var folderOn: Bool {
        get { fileArea.folderOn }
        set { fileArea.folderOn = newValue }
    }
    var folderPaused: Bool {
        get { fileArea.folderPaused }
        set { fileArea.folderPaused = newValue }
    }
    var folderPath: String {
        get { fileArea.folderPath }
        set { fileArea.folderPath = newValue }
    }
    var transfer: TransferPace {
        get { fileArea.transfer }
        set { fileArea.transfer = newValue }
    }
    var fileSending: Bool {
        get { fileArea.fileSending }
        set { fileArea.fileSending = newValue }
    }
    var launchAtLogin: Bool {
        get { settings.launchAtLogin }
        set { settings.launchAtLogin = newValue }
    }
    var menuBattery: Bool {
        get { settings.menuBattery }
        set { settings.menuBattery = newValue }
    }
    var macBattery: String {
        get { settings.macBattery }
        set { settings.macBattery = newValue }
    }
    var lockOn: Bool {
        get { settings.lockOn }
        set { settings.lockOn = newValue }
    }
    var atDesk: Bool {
        get { settings.atDesk }
        set { settings.atDesk = newValue }
    }
    var lockFar: Int {
        get { settings.lockFar }
        set { settings.lockFar = newValue }
    }
    var lockDelay: Int {
        get { settings.lockDelay }
        set { settings.lockDelay = newValue }
    }
    var autoChoice: String {
        get { settings.autoChoice }
        set { settings.autoChoice = newValue }
    }
    var autoBanner: String {
        get { settings.autoBanner }
        set { settings.autoBanner = newValue }
    }
    var callsOn: Bool {
        get { settings.callsOn }
        set { settings.callsOn = newValue }
    }
    var renameDraft: String {
        get { settings.renameDraft }
        set { settings.renameDraft = newValue }
    }
    var smsTo: String {
        get { sms.smsTo }
        set { sms.smsTo = newValue }
    }
    var smsBody: String {
        get { sms.smsBody }
        set { sms.smsBody = newValue }
    }
    var smsSim: Int {
        get { sms.smsSim }
        set { sms.smsSim = newValue }
    }
    var simCount: Int {
        get { sms.simCount }
        set { sms.simCount = newValue }
    }
}
