import AVFoundation
import CoreImage
import CoreMedia
import CoreVideo
import Foundation
import ImageIO
import VideoToolbox

/// Decodes the phone's H.264 screen. Failures increment a counter and are logged. Nothing returns quietly.
public final class H264Decoder: @unchecked Sendable {
    public var onImage: ((CGImage) -> Void)?
    public var onStatus: ((String) -> Void)?
    private let lock = NSLock()
    private var format: CMVideoFormatDescription?
    private var session: VTDecompressionSession?
    private var sps = Data()
    private var pps = Data()
    private var framesIn = 0
    private var decoded = 0
    private var dropped = 0
    private var lastStatus: OSStatus = 0
    private var waitingSince: Date?
    private var lastKeyAsk = Date.distantPast
    private let context = CIContext(options: nil)
    public var onNeedKey: (() -> Void)?

    public init() {}

    public func stats() -> (inn: Int, decoded: Int, dropped: Int, status: OSStatus) {
        lock.lock()
        defer { lock.unlock() }
        return (framesIn, decoded, dropped, lastStatus)
    }

    /// Parameter sets. The session is rebuilt only when the bytes changed.
    public func setParameterSets(sps nextSps: Data, pps nextPps: Data) {
        lock.lock()
        let same = nextSps == sps && nextPps == pps && session != nil
        if !same {
            sps = nextSps
            pps = nextPps
        }
        lock.unlock()
        if same { return }
        var desc: CMVideoFormatDescription?
        let status = nextSps.withUnsafeBytes { (sRaw: UnsafeRawBufferPointer) -> OSStatus in
            nextPps.withUnsafeBytes { (pRaw: UnsafeRawBufferPointer) -> OSStatus in
                guard let sPtr = sRaw.bindMemory(to: UInt8.self).baseAddress,
                      let pPtr = pRaw.bindMemory(to: UInt8.self).baseAddress else { return -1 }
                let ptrs: [UnsafePointer<UInt8>] = [sPtr, pPtr]
                let sizes = [nextSps.count, nextPps.count]
                return ptrs.withUnsafeBufferPointer { ptrBuf in
                    sizes.withUnsafeBufferPointer { sizeBuf in
                        CMVideoFormatDescriptionCreateFromH264ParameterSets(
                            allocator: kCFAllocatorDefault,
                            parameterSetCount: 2,
                            parameterSetPointers: ptrBuf.baseAddress!,
                            parameterSetSizes: sizeBuf.baseAddress!,
                            nalUnitHeaderLength: 4,
                            formatDescriptionOut: &desc
                        )
                    }
                }
            }
        }
        lock.lock()
        lastStatus = status
        if status != noErr || desc == nil {
            dropped += 1
            lock.unlock()
            note("mirror parameter sets failed status=\(status)")
            return
        }
        format = desc
        if let session { VTDecompressionSessionInvalidate(session) }
        session = nil
        var callback = VTDecompressionOutputCallbackRecord(
            decompressionOutputCallback: { refCon, _, status, _, buffer, _, _ in
                guard let refCon else { return }
                let me = Unmanaged<H264Decoder>.fromOpaque(refCon).takeUnretainedValue()
                if status != noErr || buffer == nil {
                    me.noteDecode(status, image: nil)
                    return
                }
                me.noteDecode(status, image: me.copy(buffer!))
            },
            decompressionOutputRefCon: Unmanaged.passUnretained(self).toOpaque()
        )
        var created: VTDecompressionSession?
        let spec: [CFString: Any] = [kCVPixelBufferPixelFormatTypeKey: kCVPixelFormatType_32BGRA]
        let made = VTDecompressionSessionCreate(
            allocator: kCFAllocatorDefault,
            formatDescription: desc!,
            decoderSpecification: nil,
            imageBufferAttributes: spec as CFDictionary,
            outputCallback: &callback,
            decompressionSessionOut: &created
        )
        lastStatus = made
        if made == noErr {
            session = created
            waitingSince = nil
        } else {
            dropped += 1
        }
        lock.unlock()
        if made != noErr {
            note("mirror session create failed status=\(made)")
        }
    }

    public func decode(avcc: Data, key: Bool) {
        lock.lock()
        framesIn += 1
        guard let live = session, let desc = format else {
            dropped += 1
            if waitingSince == nil { waitingSince = Date() }
            let waited = waitingSince.map { Date().timeIntervalSince($0) } ?? 0
            let ask = waited >= 2 && Date().timeIntervalSince(lastKeyAsk) >= 2
            if ask { lastKeyAsk = Date() }
            lock.unlock()
            if !key { note("mirror dropped a frame before the session existed") }
            if ask { onNeedKey?() }
            return
        }
        lock.unlock()
        var block: CMBlockBuffer?
        let created = CMBlockBufferCreateWithMemoryBlock(
            allocator: kCFAllocatorDefault,
            memoryBlock: nil,
            blockLength: avcc.count,
            blockAllocator: kCFAllocatorDefault,
            customBlockSource: nil,
            offsetToData: 0,
            dataLength: avcc.count,
            flags: 0,
            blockBufferOut: &block
        )
        guard created == kCMBlockBufferNoErr, let block else {
            noteDecode(created, image: nil)
            return
        }
        let copied = avcc.withUnsafeBytes { raw -> OSStatus in
            guard let base = raw.baseAddress else { return -1 }
            return CMBlockBufferReplaceDataBytes(with: base, blockBuffer: block, offsetIntoDestination: 0, dataLength: avcc.count)
        }
        guard copied == kCMBlockBufferNoErr else {
            noteDecode(copied, image: nil)
            return
        }
        var timing = CMSampleTimingInfo(duration: .invalid, presentationTimeStamp: .invalid, decodeTimeStamp: .invalid)
        var sample: CMSampleBuffer?
        var size = avcc.count
        let ready = CMSampleBufferCreateReady(
            allocator: kCFAllocatorDefault,
            dataBuffer: block,
            formatDescription: desc,
            sampleCount: 1,
            sampleTimingEntryCount: 1,
            sampleTimingArray: &timing,
            sampleSizeEntryCount: 1,
            sampleSizeArray: &size,
            sampleBufferOut: &sample
        )
        guard ready == noErr, let sample else {
            noteDecode(ready, image: nil)
            return
        }
        var info = VTDecodeInfoFlags()
        let decodedStatus = VTDecompressionSessionDecodeFrame(
            live,
            sampleBuffer: sample,
            flags: VTDecodeFrameFlags(rawValue: 0),
            frameRefcon: nil,
            infoFlagsOut: &info
        )
        if decodedStatus != noErr { noteDecode(decodedStatus, image: nil) }
    }

    /// Split NALs. SPS and PPS update the session and are removed from the sample.
    public func absorbSets(annexB: Data) -> Data {
        let nals = StageSix.splitNals(annexB)
        if nals.isEmpty { return annexB }
        var foundSps: Data?
        var foundPps: Data?
        var picture = Data()
        for nal in nals {
            if nal.isEmpty { continue }
            let type = Int(nal[nal.startIndex] & 0x1f)
            if type == 7 { foundSps = nal; continue }
            if type == 8 { foundPps = nal; continue }
            var len = Data()
            StageSix.appendInt(nal.count, 4, &len)
            picture.append(len)
            picture.append(nal)
        }
        if let foundSps, let foundPps { setParameterSets(sps: foundSps, pps: foundPps) }
        return picture
    }

    public func hasSession() -> Bool {
        lock.lock()
        defer { lock.unlock() }
        return session != nil
    }

    private func copy(_ buffer: CVImageBuffer) -> CGImage? {
        let image = CIImage(cvPixelBuffer: buffer)
        return context.createCGImage(image, from: image.extent)
    }

    private func noteDecode(_ status: OSStatus, image: CGImage?) {
        lock.lock()
        lastStatus = status
        if let image {
            decoded += 1
            waitingSince = nil
            lock.unlock()
            onImage?(image)
            return
        }
        dropped += 1
        lock.unlock()
        note("mirror decode status=\(status)")
    }

    private func note(_ line: String) {
        DiagRing.add(line)
        onStatus?(line)
    }
}

/// Assembles phone picture pieces and plays short mic clips. Screen frames go to H264Decoder.
public final class PicturePump: @unchecked Sendable {
    private let queue = DispatchQueue(label: "app.bridgelink.picture")
    public let video: H264Decoder
    private let audio = PcmPlay()
    private var mirrorParts: [Data] = []
    private var camParts: [Data] = []
    private var sps: Data?
    private var pps: Data?
    private var pieces = 0
    private var assembled = 0
    private var lastLog = Date.distantPast
    public var onCamera: ((CGImage) -> Void)?
    public var onNeedKey: (() -> Void)?
    public var onStatus: ((String) -> Void)?

    public init(video: H264Decoder = H264Decoder()) {
        self.video = video
        video.onNeedKey = { [weak self] in self?.onNeedKey?() }
        video.onStatus = { [weak self] line in self?.onStatus?(line) }
    }

    public func submit(_ blobs: [Data]) {
        if blobs.isEmpty { return }
        let copy = blobs
        queue.async { [weak self] in
            guard let self else { return }
            for blob in copy { self.decode(blob) }
        }
    }

    private func decode(_ raw: Data) {
        guard let piece = StageSix.unpack(raw) else {
            DiagRing.add("mirror piece rejected bytes=\(raw.count)")
            return
        }
        pieces += 1
        if piece.stream == 1 && piece.flags & 2 != 0 {
            takeSets(piece.data)
            logRate()
            return
        }
        if piece.stream == 1 {
            guard let whole = StageSix.assemble(&mirrorParts, part: piece.part, parts: piece.parts, data: piece.data) else { return }
            assembled += 1
            let sample = video.absorbSets(annexB: whole)
            if sample.isEmpty {
                logRate()
                return
            }
            let key = piece.flags & 1 != 0 || StageSix.nalType(whole) == 5
            if !video.hasSession() && !key {
                video.decode(avcc: Data(), key: false)
                logRate()
                return
            }
            video.decode(avcc: sample, key: key)
            logRate()
            return
        }
        if piece.stream == 2 {
            guard let whole = StageSix.assemble(&camParts, part: piece.part, parts: piece.parts, data: piece.data) else { return }
            if let image = Self.jpeg(whole) {
                let callback = onCamera
                DispatchQueue.main.async { callback?(image) }
            } else {
                DiagRing.add("camera frame was not a picture bytes=\(whole.count)")
            }
            return
        }
        if piece.stream == 3 {
            audio.play(piece.data)
        }
    }

    private func takeSets(_ data: Data) {
        guard data.count > 4 else {
            DiagRing.add("mirror parameter piece too short")
            return
        }
        let nal = data.count >= 4 && data[data.startIndex] == 0 ? Data(data.dropFirst(4)) : data
        let type = Int(nal.first ?? 0) & 0x1f
        if type == 7 { sps = nal }
        if type == 8 { pps = nal }
        if let sps, let pps { video.setParameterSets(sps: sps, pps: pps) }
    }

    private func logRate() {
        if Date().timeIntervalSince(lastLog) < 1 { return }
        lastLog = Date()
        let stats = video.stats()
        let line = "mirror pieces=\(pieces) assembled=\(assembled) decoded=\(stats.decoded) dropped=\(stats.dropped) status=\(stats.status)"
        DiagRing.add(line)
        onStatus?(line)
    }

    private static func jpeg(_ data: Data) -> CGImage? {
        guard let source = CGImageSourceCreateWithData(data as CFData, nil) else { return nil }
        return CGImageSourceCreateImageAtIndex(source, 0, nil)
    }
}

final class PcmPlay {
    private let engine = AVAudioEngine()
    private let player = AVAudioPlayerNode()
    private let format = AVAudioFormat(standardFormatWithSampleRate: 16_000, channels: 1)
    private var started = false

    func play(_ pcm: Data) {
        guard let format, pcm.count >= 2 else { return }
        if !started {
            engine.attach(player)
            engine.connect(player, to: engine.mainMixerNode, format: format)
            try? engine.start()
            player.play()
            started = true
        }
        let frames = pcm.count / 2
        guard let buffer = AVAudioPCMBuffer(pcmFormat: format, frameCapacity: AVAudioFrameCount(frames)) else { return }
        buffer.frameLength = AVAudioFrameCount(frames)
        guard let dst = buffer.floatChannelData?[0] else { return }
        pcm.withUnsafeBytes { raw in
            let src = raw.bindMemory(to: Int16.self)
            for i in 0..<frames {
                dst[i] = Float(Int16(littleEndian: src[i])) / 32768
            }
        }
        player.scheduleBuffer(buffer, completionHandler: nil)
    }
}
