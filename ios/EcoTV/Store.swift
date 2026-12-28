import Foundation

/// Everything the screens read: saved playlists, the merged channel list, the guide.
@MainActor
final class Store: ObservableObject {
    @Published var playlists: [SavedPlaylist] = []
    @Published var channels: [Channel] = []
    @Published var guide: [String: [Programme]] = [:]
    @Published var loading = false
    @Published var status: String = ""
    @Published var hiddenGroups: Set<String> = []
    @Published var hiddenChannels: Set<String> = []

    private let key = "eco.playlists"

    init() {
        load()
        if playlists.isEmpty {
            playlists = [SavedPlaylist(id: "free", name: "القنوات المجانية", kind: "asset", url: "asset://free.m3u")]
            save()
        }
    }

    func load() {
        guard let data = UserDefaults.standard.data(forKey: key),
              let list = try? JSONDecoder().decode([SavedPlaylist].self, from: data) else { return }
        playlists = list
        if let h = UserDefaults.standard.array(forKey: "eco.hiddenGroups") as? [String] { hiddenGroups = Set(h) }
        if let h = UserDefaults.standard.array(forKey: "eco.hiddenChannels") as? [String] { hiddenChannels = Set(h) }
    }

    func save() {
        if let data = try? JSONEncoder().encode(playlists) { UserDefaults.standard.set(data, forKey: key) }
        UserDefaults.standard.set(Array(hiddenGroups), forKey: "eco.hiddenGroups")
        UserDefaults.standard.set(Array(hiddenChannels), forKey: "eco.hiddenChannels")
    }

    func refresh() async {
        loading = true
        status = "جاري التحديث"
        var merged: [Channel] = []
        var seen = Set<String>()
        for p in playlists where p.enabled {
            do {
                let list = try await fetch(p)
                for c in list {
                    let k = NameClean.key(c.name) + "|" + c.group
                    if seen.insert(k).inserted { merged.append(c) }
                }
            } catch {
                status = "تعذر تحميل \(p.name)"
            }
        }
        channels = merged.filter { !hiddenGroups.contains(($0.playlist ?? "") + "|" + $0.group)
            && !hiddenChannels.contains(($0.playlist ?? "") + "|" + $0.name) }
        loading = false
        if !channels.isEmpty { status = "" }
    }

    private func fetch(_ p: SavedPlaylist) async throws -> [Channel] {
        if p.kind == "asset", p.url.hasPrefix("asset://") {
            let name = String(p.url.dropFirst("asset://".count))
            guard let path = Bundle.main.path(forResource: name, ofType: nil),
                  let text = try? String(contentsOfFile: path, encoding: .utf8) else { return [] }
            return M3UParser.parse(text, playlist: p.name)
        }
        if p.kind == "xtream" {
            let base = p.host.hasSuffix("/") ? String(p.host.dropLast()) : p.host
            let url = "\(base)/player_api.php?username=\(p.user)&password=\(p.pass)&action=get_live_streams"
            let (data, _) = try await URLSession.shared.data(from: URL(string: url)!)
            let rows = (try? JSONSerialization.jsonObject(with: data)) as? [[String: Any]] ?? []
            return rows.compactMap { row in
                guard let id = row["stream_id"] as? Int else { return nil }
                let name = row["name"] as? String ?? "Channel \(id)"
                let logo = row["stream_icon"] as? String
                let group = row["category_name"] as? String ?? "Ungrouped"
                return Channel(id: "\(p.name)|\(id)", name: name,
                               url: "\(base)/live/\(p.user)/\(p.pass)/\(id).m3u8",
                               logo: logo, group: group, number: id, tvgId: nil, playlist: p.name)
            }
        }
        guard let u = URL(string: p.url) else { return [] }
        let (data, _) = try await URLSession.shared.data(from: u)
        let text = String(decoding: data, as: UTF8.self)
        return M3UParser.parse(text, playlist: p.name)
    }

    func now(on channel: Channel) -> Programme? {
        let list = guide[channel.tvgId ?? NameClean.key(channel.name)] ?? []
        let t = Date()
        return list.first { $0.start <= t && t < $0.end }
    }
}
