import AppKit
import SwiftUI

struct PhotosPane: View {
    @EnvironmentObject private var model: LinkModel

    var body: some View {
        ThemePage {
            ThemeTitle(text: "Photos") {
                ThemeButton("Refresh") { model.askPhotos(0) }
            }
            Text("Recent photos from the phone, newest first. Thirty at a time. Nothing is listed while phone photos are off.")
                .font(Theme.caption)
                .foregroundStyle(Theme.secondary)
            if !model.photosOn {
                ThemeCard {
                    Text("Turn on phone photos in Settings.")
                        .font(Theme.body)
                        .foregroundStyle(Theme.text)
                    ThemeButton("Turn phone photos on", kind: .accent, expands: false) { model.setPhotos(true) }
                }
            }
            ThemeButton("Save selected to Downloads/BridgeLink", expands: false) { model.saveSelectedPhotos() }
            if model.phonePhotos.isEmpty {
                ThemeEmpty(title: "No photos yet", line: "Turn on phone photos, then tap Refresh.", height: 160)
            } else {
                ThemeCard {
                    ForEach(model.phonePhotos) { photo in
                        HStack(spacing: 12) {
                            Toggle(isOn: Binding(
                                get: { model.photoPicked.contains(photo.id) },
                                set: { on in
                                    if on { model.photoPicked.insert(photo.id) } else { model.photoPicked.remove(photo.id) }
                                }
                            )) {
                                Text("Select")
                                    .font(Theme.caption)
                                    .foregroundStyle(Theme.secondary)
                            }
                            .toggleStyle(PillToggleStyle())
                            .accessibilityLabel("Select \(photo.name)")
                            .accessibilityValue(model.photoPicked.contains(photo.id) ? "On" : "Off")
                            .frame(maxWidth: 140)
                            if let data = photo.thumb, let image = image(data) {
                                Image(nsImage: image)
                                    .resizable()
                                    .frame(width: 48, height: 48)
                                    .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
                                    .accessibilityLabel(photo.name)
                            }
                            Text(photo.name)
                                .font(Theme.body)
                                .foregroundStyle(Theme.text)
                                .lineLimit(1)
                        }
                    }
                }
            }
            if model.photoMore {
                ThemeButton("Load more", expands: false) { model.askPhotos(model.phonePhotos.count) }
            }
        }
        .onAppear { if model.photosOn { model.askPhotos(0) } }
    }

    private func image(_ data: Data) -> NSImage? {
        NSImage(data: data)
    }
}
