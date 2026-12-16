import SwiftUI

/// Old name. Screens use Theme.accent.
let bridgeAccent = Theme.accent

struct LinkDot: View {
    let phase: Phase
    /// A white ring when the dot sits on the teal hero, so it stays visible.
    var onHero = false

    var body: some View {
        Circle()
            .fill(color)
            .frame(width: 10, height: 10)
            .overlay(Circle().stroke(Theme.onHero, lineWidth: onHero ? 2 : 0))
            .padding(onHero ? 2 : 1)
            .accessibilityLabel(label)
    }

    private var color: Color {
        switch phase {
        case .paired: return Theme.connected
        case .listening, .idle: return Theme.warning
        case .failed: return Theme.failed
        }
    }

    private var label: String {
        switch phase {
        case .paired: return "Connected"
        case .listening: return "Waiting"
        case .idle: return "Starting"
        case .failed: return "Needs attention"
        }
    }
}

struct EmptyNote: View {
    let symbol: String
    let title: String
    let line: String

    var body: some View {
        VStack(spacing: Theme.s8) {
            Image(systemName: symbol)
                .font(Theme.pageTitle)
                .foregroundStyle(Theme.secondary)
                .accessibilityLabel(title)
                .help(title)
            Text(title).font(Theme.cardTitle).foregroundStyle(Theme.text)
            Text(line).font(Theme.caption).foregroundStyle(Theme.secondary).multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, Theme.s12)
    }
}

struct CardBox<Content: View>: View {
    @ViewBuilder var content: () -> Content

    var body: some View {
        VStack(alignment: .leading, spacing: Theme.s8, content: content)
            .padding(Theme.s16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Theme.card, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(Theme.cardBorder, lineWidth: 1))
    }
}

extension View {
    /// A file dropped on the window or the menu panel is sent to the phone.
    @MainActor
    func bridgeDrop(_ model: LinkModel) -> some View {
        onDrop(of: [.fileURL], isTargeted: nil) { providers in
            for provider in providers {
                provider.loadItem(forTypeIdentifier: "public.file-url", options: nil) { item, _ in
                    let url: URL?
                    if let data = item as? Data {
                        url = URL(dataRepresentation: data, relativeTo: nil)
                    } else {
                        url = item as? URL
                    }
                    guard let url else { return }
                    Task { @MainActor in model.sendFile(url) }
                }
            }
            return !providers.isEmpty
        }
    }
}

@MainActor
func phoneTitle(_ phase: Phase) -> String {
    if case .paired(let name) = phase { return name }
    return "No phone"
}

@MainActor
func statusLine(_ model: LinkModel) -> String {
    switch model.phase {
    case .idle: return "Starting…"
    case .listening:
        if model.phoneList.isEmpty { return "No phone paired. Open BridgeLink, then Pair new phone." }
        return "Waiting for your phone on port \(model.listenPort)"
    case .paired: return "Connected"
    case .failed(let reason): return reason
    }
}
