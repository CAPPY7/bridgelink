import AppKit
import BridgeLinkCore
import CoreImage
import Darwin
import Foundation
import Network
import Security
import ServiceManagement
import SwiftUI
import UniformTypeIdentifiers
import UserNotifications

/// Holds the read buffer so the network callback does not capture a non-sendable value.
private final class FrameHold: @unchecked Sendable {
    var buffer: FrameBuffer
    init(_ buffer: FrameBuffer) { self.buffer = buffer }
}

extension LinkModel {
    func start() {
        listenAttempt = 0
        retryFailures = 0
        lastListenError = nil
        six.onDecoded = { [weak self] in
            guard let self else { return }
            self.mirrorLive.frame(nowMs: self.clockMs())
            self.six.mirrorStatus = self.mirrorLive.line
            self.auto.noteUse("Mirror", nowMs: self.clockMs())
        }
        if UserDefaults.standard.object(forKey: "listenPort") != nil {
            let saved = UserDefaults.standard.integer(forKey: "listenPort")
            listenPort = ListenPlan.port(saved: saved, attempt: 0, lastError: nil)
        }
        openListener()
        MacWake.install(self)
        armAutoClock()
    }

    func openListener() {
        listenerGen += 1
        let gen = listenerGen
        listener?.cancel()
        let saved = UserDefaults.standard.object(forKey: "listenPort") == nil ? Int(listenPort) : UserDefaults.standard.integer(forKey: "listenPort")
        let portNumber = ListenPlan.port(saved: saved, attempt: listenAttempt, lastError: lastListenError)
        guard let port = NWEndpoint.Port(rawValue: portNumber) else { return }
        do {
            let loaded = try MacIdentity.load()
            fingerprint = loaded.fingerprint
            let tls = NWProtocolTLS.Options()
            guard let secIdentity = sec_identity_create(loaded.identity) else {
                phase = .failed("Could not use the TLS identity")
                return
            }
            sec_protocol_options_set_local_identity(tls.securityProtocolOptions, secIdentity)
            let params = NWParameters(tls: tls)
            params.allowLocalEndpointReuse = true
            let listener = try NWListener(using: params, on: port)
            let txt = NWTXTRecord(["fp": fingerprint])
            listener.service = NWListener.Service(name: "BridgeLink", type: "_bridgelink._tcp", domain: nil, txtRecord: txt)
            listener.newConnectionHandler = { [weak self] connection in
                Task { @MainActor in self?.accept(connection) }
            }
            listener.stateUpdateHandler = { [weak self] state in
                Task { @MainActor in
                    guard let self, self.listenerGen == gen else { return }
                    switch state {
                    case .ready:
                        let step = ListenRetry.ready()
                        self.listenPort = listener.port?.rawValue ?? portNumber
                        self.listenAttempt = step.portAttempt
                        self.retryFailures = step.failures
                        self.lastListenError = nil
                        self.listenerReady = true
                        UserDefaults.standard.set(Int(self.listenPort), forKey: "listenPort")
                        DiagRing.add("listener ready port=\(self.listenPort)")
                        if case .paired = self.phase {} else { self.phase = .listening }
                    case .failed(let error):
                        let code = Self.errnoCode(error)
                        let step = ListenRetry.failed(portAttempt: self.listenAttempt, failures: self.retryFailures, errno: code)
                        self.listenAttempt = step.portAttempt
                        self.retryFailures = step.failures
                        self.lastListenError = step.lastError
                        self.listenerReady = false
                        DiagRing.add("listener failed port=\(portNumber) errno=\(code)")
                        let delay = step.delay
                        self.queue.asyncAfter(deadline: .now() + delay) {
                            Task { @MainActor in
                                guard self.listenerGen == gen else { return }
                                self.openListener()
                            }
                        }
                    case .waiting(let error):
                        self.listenerReady = false
                        let code = Self.errnoCode(error)
                        let step = ListenRetry.failed(portAttempt: self.listenAttempt, failures: self.retryFailures, errno: code)
                        self.listenAttempt = step.portAttempt
                        self.retryFailures = step.failures
                        self.lastListenError = step.lastError
                        DiagRing.add("listener waiting port=\(portNumber) errno=\(code)")
                        let delay = step.delay
                        self.queue.asyncAfter(deadline: .now() + delay) {
                            Task { @MainActor in
                                guard self.listenerGen == gen else { return }
                                self.openListener()
                            }
                        }
                    default:
                        break
                    }
                }
            }
            listener.start(queue: queue)
            self.listener = listener
        } catch {
            phase = .failed("Could not start the listener.")
        }
    }

    func watchNetwork() {
        let monitor = NWPathMonitor()
        pathMonitor = monitor
        monitor.pathUpdateHandler = { [weak self] path in
            Task { @MainActor in
                self?.networkPath(path.status == .satisfied)
            }
        }
        monitor.start(queue: queue)
    }

    /// The path monitor calls this. Unsatisfied drops the live link and does not dial another host.
    func networkPath(_ satisfied: Bool) {
        refreshAddresses()
        if satisfied {
            if !listenerReady {
                retryFailures = 0
                openListener()
            }
            return
        }
        live?.cancel()
        live = nil
        liveDeviceId = ""
        MacInput.releaseHeld()
        if case .paired = phase { phase = .listening }
        note("The Wi-Fi link dropped. Stay on the same Wi-Fi.")
    }

    func refreshAddresses() {
        let list = Self.lanAddresses()
        addressChoices = list
        addresses = list.isEmpty ? "No Wi-Fi address yet" : list.joined(separator: "\n")
        if chosenAddress.isEmpty || !list.contains(chosenAddress) {
            chosenAddress = list.first ?? ""
        }
    }

    func armPinClock() {
        let clock = DispatchSource.makeTimerSource(queue: queue)
        clock.schedule(deadline: .now() + 1, repeating: 1)
        clock.setEventHandler { [weak self] in
            Task { @MainActor in
                self?.pinTick(now: Int64(Date().timeIntervalSince1970 * 1000))
            }
        }
        pinClock = clock
        clock.resume()
    }

    /// One second of pairing mode. It closes by itself after two minutes; it never renews on its own.
    func pinTick(now: Int64) {
        guard session.pairingOpen else { return }
        if !pairWindow.isOpen(now: now) {
            closePairing(PairWords.timedOut)
            return
        }
        pinLeft = pairWindow.secondsLeft(now: now)
    }

    func armSilenceClock() {
        let clock = DispatchSource.makeTimerSource(queue: queue)
        clock.schedule(deadline: .now() + 20, repeating: 20)
        clock.setEventHandler { [weak self] in
            Task { @MainActor in
                self?.heartbeatTick()
            }
        }
        silenceClock = clock
        clock.resume()
    }

    /// One pass of the periodic link tick. The timer calls this. Android's matching timer is 20 seconds.
    func heartbeatTick() {
        guard case .paired = phase else { return }
        if Date().timeIntervalSince(lastRx) > 45 {
            live?.cancel()
            live = nil
            liveDeviceId = ""
            MacInput.releaseHeld()
            phase = .listening
            note("The phone went quiet. Still listening.")
        } else {
            sendMacBattery()
        }
    }

    func accept(_ connection: NWConnection) {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let ip = Self.endpointHost(connection)
        guard let id = admitPending(connection, ip: ip, now: now) else {
            connection.cancel()
            note("Refused an extra connection so a real phone can still pair.")
            return
        }
        connection.stateUpdateHandler = { [weak self] state in
            Task { @MainActor in
                guard let self, self.pendingSet.contains(id.uuidString), self.liveID != id else { return }
                if case .failed = state {
                    self.finishPending(id)
                    self.note("A connection failed before it paired. The current phone stays linked.")
                }
            }
        }
        connection.start(queue: queue)
        DiagRing.add("accepted connection")
        receive(connection, id: id, buffer: FrameBuffer())
        queue.asyncAfter(deadline: .now() + 10) { [weak self] in
            Task { @MainActor in
                guard let self, self.pendingSet.contains(id.uuidString), self.liveID != id else { return }
                if self.sasConnectionID == id { return }
                connection.cancel()
                self.finishPending(id)
                self.note("A connection did not pair in time.")
            }
        }
        queue.asyncAfter(deadline: .now() + 120) { [weak self] in
            Task { @MainActor in
                guard let self, self.sasConnectionID == id, self.liveID != id else { return }
                connection.cancel()
                self.clearSas()
                self.finishPending(id)
                self.note("The match code expired. Connect again.")
            }
        }
    }

    /// Puts a new connection on the waiting list under its own id. Nil when the total cap (4),
    /// the per-address cap (2), or an address block says no. Nothing here replaces another waiting connection.
    func admitPending(_ connection: NWConnection, ip: String, now: Int64) -> UUID? {
        let fromIP = pendingIPs.values.filter { $0 == ip }.count
        if !pendingGate.admit(ip: ip, openCount: pendingSet.count, openFromIP: fromIP, now: now) { return nil }
        let id = UUID()
        pendingLinks[id] = connection
        pendingIPs[id] = ip
        pendingSet.add(id.uuidString)
        pendingCount = pendingSet.count
        return id
    }

    /// Takes one id off the waiting list. Safe to call twice, and for an id that was promoted.
    func finishPending(_ id: UUID) {
        pendingLinks.removeValue(forKey: id)
        pendingIPs.removeValue(forKey: id)
        _ = pendingSet.remove(id.uuidString)
        pendingCount = pendingSet.count
        if sasConnectionID == id { clearSas() }
    }

    func receive(_ connection: NWConnection, id: UUID, buffer: FrameBuffer) {
        let pump = six.pump
        let hold = FrameHold(buffer)
        connection.receive(minimumIncompleteLength: 1, maximumLength: 65_536) { [weak self] data, _, isComplete, error in
            guard let self else { return }
            var failed = false
            var items: [Incoming] = []
            if let data {
                do {
                    items = try hold.buffer.pushAll(data)
                } catch {
                    failed = true
                }
            }
            let lanes = PictureLane.route(items)
            let jsons = lanes.json
            let next = hold.buffer
            Task { @MainActor in
                if self.liveID != id && !self.pendingSet.contains(id.uuidString) { return }
                let stillPending = self.liveID != id
                if PictureGate.allow(isLive: self.liveID == id) {
                    pump.submit(lanes.pictures)
                }
                if failed {
                    connection.cancel()
                    self.note("Closed a connection that sent too much data.")
                    return
                }
                for message in jsons {
                    self.handle(message, connection: connection, id: id, pending: stillPending)
                }
                if isComplete || error != nil {
                    // Always clear the id, live or not, so the waiting count can never fill up with old links.
                    self.finishPending(id)
                    if self.liveID == id {
                        self.live = nil
                        MacInput.releaseHeld()
                        self.phase = .listening
                        self.note("Phone disconnected")
                        self.armLeaveLock()
                    }
                    return
                }
                self.receive(connection, id: id, buffer: next)
            }
        }
    }

    static func errnoCode(_ error: NWError) -> Int32 {
        if case .posix(let code) = error { return code.rawValue }
        return -1
    }
}
