import AppKit
import BridgeLinkCore
import SwiftUI

struct PhotosPane: View {
    var model: LinkModel
    @Environment(\.pageStamp) private var pageStamp

    var body: some View {
        let _ = pageStamp
        ThemePage {
            ThemeTitle(text: "Photos") {
                ThemeButton("Refresh", symbol: "arrow.clockwise") { model.askPhotos(0) }
            }
            Text("Recent photos from the phone, newest first. Thirty at a time. Nothing is listed while phone photos are off.")
                .font(Theme.listen)
                .foregroundStyle(Theme.secondary)
            LoadStatus(sentence: model.loads.sentence("photos"), failed: model.loads.failed("photos")) {
                model.askPhotos(0)
            }
            if !model.photosOn {
                ThemeCard {
                    HStack(spacing: Theme.s12) {
                        ThemeWell(symbol: "photo")
                        Text("Turn on phone photos in Settings.")
                            .font(Theme.body)
                            .foregroundStyle(Theme.text)
                        Spacer(minLength: Theme.s8)
                        ThemeButton("Turn phone photos on", kind: .accent, expands: false) { model.setPhotos(true) }
                    }
                }
            }
            if model.photosOn && model.photos.phoneSaysOff {
                ThemeCard {
                    HStack(spacing: Theme.s12) {
                        ThemeWell(symbol: "iphone")
                        Text(AskWords.photosOff)
                            .font(Theme.body)
                            .foregroundStyle(Theme.text)
                            .fixedSize(horizontal: false, vertical: true)
                        Spacer(minLength: Theme.s8)
                        ThemeButton("Try again", expands: false) { model.askPhotos(0) }
                    }
                }
            }
            if !model.phonePhotos.isEmpty {
                HStack(spacing: Theme.s12) {
                    ThemeButton(model.photoGrid.selectLabel(), symbol: "checkmark.circle", expands: false) {
                        model.selectPhotos(model.phonePhotos.map(\.id))
                    }
                    .help(model.photoGrid.selectLabel())
                    ThemeButton(model.photoGrid.saveTitle(), symbol: "square.and.arrow.down", kind: .accent, expands: false) { model.saveSelectedPhotos() }
                        .help("Save the selected photos")
                    Spacer(minLength: Theme.s8)
                }
            }
            if model.phonePhotos.isEmpty && !model.loads.failed("photos") && !model.loads.loading("photos") {
                ThemeEmpty(title: MacPageState.empty("photos"), line: "Turn on phone photos, then tap Refresh.", height: 160)
            } else {
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 120), spacing: Theme.s12)], spacing: Theme.s12) {
                    ForEach(Array(model.phonePhotos.prefix(model.photoGrid.visibleCount(model.phonePhotos.count)))) { photo in
                        tile(photo)
                    }
                }
            }
            if model.photoMore || model.photoGrid.canLoadMore(model.phonePhotos.count) {
                ThemeButton("Load more", expands: false) {
                    model.photoGrid.loadMore(total: model.phonePhotos.count + model.photoGrid.pageSize)
                    model.askPhotos(model.phonePhotos.count)
                }
            }
        }
        .onAppear { if model.photosOn { model.askPhotos(0) } }
    }

    private func tile(_ photo: PhonePhoto) -> some View {
        let on = model.photoPicked.contains(photo.id)
        return Button {
            model.togglePhoto(photo.id)
        } label: {
            ZStack(alignment: .topTrailing) {
                Group {
                    if let raw = photo.thumb, let image = model.thumbs.image(id: photo.id, data: raw) {
                        Image(nsImage: image).resizable().scaledToFill()
                    } else {
                        // Round feedback2: a tile waiting for its picture shows a small spinner, not an empty box.
                        ZStack {
                            Theme.fieldBg
                            ProgressView()
                                .controlSize(.small)
                                .accessibilityLabel("Loading photo")
                        }
                    }
                }
                .frame(minHeight: 96)
                .frame(maxWidth: .infinity)
                .clipShape(RoundedRectangle(cornerRadius: Theme.radiusL, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: Theme.radiusL, style: .continuous)
                        .stroke(on ? Theme.accent : Theme.cardBorder, lineWidth: on ? 3 : 1)
                )
                if on {
                    Image(systemName: "checkmark")
                        .font(Theme.small)
                        .foregroundStyle(Theme.onAccent)
                        .frame(width: 22, height: 22)
                        .background(Circle().fill(Theme.accent))
                        .padding(Theme.s8)
                        .help("Selected")
                }
            }
        }
        .buttonStyle(.plain)
        .aspectRatio(1, contentMode: .fit)
        .help(photo.name)
        .accessibilityLabel(photo.name)
        .accessibilityValue(on ? "Selected" : "Not selected")
    }
}
