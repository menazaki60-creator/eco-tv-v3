import Foundation

/// Reads an M3U / M3U8 playlist into channels with groups, logos and numbers.
enum M3UParser {
    static func parse(_ text: String, playlist: String?) -> [Channel] {
        var out: [Channel] = []
        var attrs: [String: String] = [:]
        var title: String?
        var group: String?
        var number = 0
        for rawLine in text.split(whereSeparator: \.isNewline) {
            let line = rawLine.trimmingCharacters(in: .whitespaces)
            if line.isEmpty { continue }
            if line.hasPrefix("#EXTINF") {
                let body = line.components(separatedBy: ":").dropFirst().joined(separator: ":")
                attrs = attributes(body)
                title = titleAfterComma(body)
                group = attrs["group-title"]
            } else if line.hasPrefix("#EXTGRP") {
                group = line.components(separatedBy: ":").dropFirst().joined(separator: ":").trimmingCharacters(in: .whitespaces)
            } else if line.hasPrefix("#") {
                continue
            } else if line.contains("://") {
                number += 1
                let name = (title ?? attrs["tvg-name"] ?? line).trimmingCharacters(in: .whitespaces)
                out.append(Channel(
                    id: "\(playlist ?? "")|\(line)",
                    name: name.isEmpty ? line : name,
                    url: line,
                    logo: attrs["tvg-logo"],
                    group: group ?? "Ungrouped",
                    number: number,
                    tvgId: attrs["tvg-id"],
                    playlist: playlist
                ))
                attrs = [:]; title = nil; group = nil
            }
        }
        return out
    }

    private static func attributes(_ body: String) -> [String: String] {
        var out: [String: String] = [:]
        let re = try! NSRegularExpression(pattern: "([A-Za-z0-9_.\\-]+)\\s*=\\s*\"([^\"]*)\"")
        for m in re.matches(in: body, range: NSRange(body.startIndex..., in: body)) {
            if let k = Range(m.range(at: 1), in: body), let v = Range(m.range(at: 2), in: body) {
                out[String(body[k]).lowercased()] = String(body[v])
            }
        }
        return out
    }

    private static func titleAfterComma(_ body: String) -> String? {
        var inQuotes = false
        var last = -1
        for (i, c) in body.enumerated() {
            if c == "\"" { inQuotes.toggle() }
            if c == ",", !inQuotes { last = i }
        }
        guard last >= 0 else { return nil }
        let idx = body.index(body.startIndex, offsetBy: last + 1)
        let t = body[idx...].trimmingCharacters(in: .whitespaces)
        return t.isEmpty ? nil : t
    }
}
