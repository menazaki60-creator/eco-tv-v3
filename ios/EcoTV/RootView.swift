import SwiftUI

struct RootView: View {
    @StateObject private var store = Store()
    @State private var open: Channel?

    var body: some View {
        NavigationStack {
            List {
                if !store.status.isEmpty {
                    Text(store.status).font(.footnote).foregroundStyle(.secondary)
                }
                ForEach(store.groups, id: \.self) { group in
                    Section(header: Text(NameClean.display(group))) {
                        ForEach(store.channels.filter { $0.group == group }) { ch in
                            Button {
                                open = ch
                            } label: {
                                HStack {
                                    LogoView(url: ch.logo, size: 22)
                                    Text(NameClean.display(ch.name)).lineLimit(1)
                                    Spacer()
                                    if let now = store.now(on: ch) {
                                        Text(now.title).font(.caption).foregroundStyle(.secondary).lineLimit(1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            .navigationTitle("Eco TV")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("تحديث") { Task { await store.refresh() } }
                }
            }
            .task { if store.channels.isEmpty { await store.refresh() } }
            .fullScreenCover(item: $open) { ch in
                if let url = URL(string: ch.url) { PlayerView(url: url) }
            }
        }
    }
}

extension Store {
    var groups: [String] {
        var seen = Set<String>(); var out: [String] = []
        for c in channels where seen.insert(c.group).inserted { out.append(c.group) }
        return out
    }
}

struct LogoView: View {
    let url: String?
    let size: CGFloat
    var body: some View {
        AsyncImage(url: url.flatMap(URL.init(string:))) { img in
            img.resizable().scaledToFit()
        } placeholder: {
            Color.clear
        }
        .frame(width: size, height: size)
    }
}
