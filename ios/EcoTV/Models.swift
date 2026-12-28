import Foundation

struct Channel: Identifiable, Hashable {
    let id: String
    let name: String
    let url: String
    let logo: String?
    let group: String
    let number: Int
    let tvgId: String?
    let playlist: String?
}

struct Programme: Identifiable, Hashable {
    let id = UUID()
    let channelId: String
    let title: String
    let desc: String?
    let start: Date
    let end: Date
    let category: String?
}

struct SavedPlaylist: Identifiable, Codable, Hashable {
    var id: String
    var name: String
    var kind: String        // "xtream" or "m3u"
    var host: String = ""
    var user: String = ""
    var pass: String = ""
    var url: String = ""
    var enabled: Bool = true
}

/// The cleaning the Android build uses: "NM: beIN SPORTS 1 hevc" becomes "beIN Sports 1".
enum NameClean {
    private static let prefix = try! NSRegularExpression(
        pattern: "^(nm|ar|fr|uk|us|de|es|it|tr|en|f|hd|sd|tv|ch|channel)\\s*[:|\\-]\\s*",
        options: [.caseInsensitive])
    private static let brackets = try! NSRegularExpression(pattern: "[\\[\\(\\{][^\\]\\)\\}]*[\\]\\)\\}]")
    private static let quality = try! NSRegularExpression(
        pattern: "\\b(fhd|uhd|hd|sd|hq|4k|8k|raw|hevc|h\\.?265|h\\.?264|avc|vip|plus|backup|test|multi|1080[pi]?|720[pi]?|576[pi]?|480[pi]?|2160p)\\b",
        options: [.caseInsensitive])
    private static let acronyms: Set<String> = ["TV","MBC","BBC","CNN","MTV","LBC","OTV","NBN","RT","DW","CCTV","ATV","SBS","ABC","NBC","CBS","UAE","USA","UK","FM","HBO","NBA"]

    private static func strip(_ raw: String) -> String {
        var s = raw
        for r in [prefix, brackets, quality] {
            s = r.stringByReplacingMatches(in: s, range: NSRange(s.startIndex..., in: s), withTemplate: " ")
        }
        s = s.replacingOccurrences(of: "_", with: " ")
        s = s.replacingOccurrences(of: "\\s+", with: " ", options: .regularExpression)
        return s.trimmingCharacters(in: .whitespaces)
    }

    static func display(_ raw: String) -> String {
        let s = strip(raw)
        if s.isEmpty { return raw }
        return s.split(separator: " ").map { word -> String in
            let w = String(word)
            if acronyms.contains(w.uppercased()) { return w.uppercased() }
            if w.count > 1, w == w.uppercased(), w.rangeOfCharacter(from: .letters) != nil {
                return w.lowercased().capitalized
            }
            return w
        }.joined(separator: " ")
    }

    static func key(_ raw: String) -> String {
        var s = strip(raw.lowercased())
        s = s.replacingOccurrences(of: "[^0-9a-z\\u{0600}-\\u{06FF}]+", with: " ", options: .regularExpression)
        return s.replacingOccurrences(of: "\\s+", with: " ", options: .regularExpression)
            .trimmingCharacters(in: .whitespaces)
    }
}
