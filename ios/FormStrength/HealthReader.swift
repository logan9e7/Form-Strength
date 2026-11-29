import Foundation
import HealthKit

/// Foreground read-only queries. Absence never means zero or permission granted.
final class HealthReader {
    private let store = HKHealthStore()
    private let quantities: [(String, HKQuantityTypeIdentifier, HKUnit)] = [
        ("active", .activeEnergyBurned, .kilocalorie()), ("basal", .basalEnergyBurned, .kilocalorie()),
        ("steps", .stepCount, .count()), ("distance", .distanceWalkingRunning, .meter())
    ]
    func status() -> [String: Any] {
        let requested = UserDefaults.standard.bool(forKey: "healthRequested")
        return ["supported": HKHealthStore.isHealthDataAvailable(), "requested": requested,
                "active": requested, "total": requested, "steps": requested, "distance": requested, "sleep": requested,
                "zone": TimeZone.current.identifier]
    }
    func connect(_ completion: @escaping (String?) -> Void) {
        guard HKHealthStore.isHealthDataAvailable() else { completion("Apple Health is unavailable on this device."); return }
        var types = Set<HKObjectType>(quantities.compactMap { HKQuantityType.quantityType(forIdentifier: $0.1) })
        if let sleep = HKCategoryType.categoryType(forIdentifier: .sleepAnalysis) { types.insert(sleep) }
        store.requestAuthorization(toShare: [], read: types) { success, error in
            DispatchQueue.main.async {
                if success { UserDefaults.standard.set(true, forKey: "healthRequested") }
                completion(error == nil && success ? nil : "Apple Health authorization could not finish. Retry from Device details.")
            }
        }
    }
    func read(day: String, completion: @escaping ([String: Any]) -> Void) {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = .current
        let format = DateFormatter(); format.locale = Locale(identifier: "en_US_POSIX"); format.calendar = calendar; format.timeZone = calendar.timeZone; format.dateFormat = "yyyy-MM-dd"; format.isLenient = false
        guard day.count == 10, let start = format.date(from: day), format.string(from: start) == day,
              start <= Date(), let end = calendar.date(byAdding: .day, value: 1, to: start),
              let noon = calendar.date(bySettingHour: 12, minute: 0, second: 0, of: start),
              let sleepStart = calendar.date(byAdding: .day, value: -1, to: noon), HKHealthStore.isHealthDataAvailable() else {
            completion(["error": "Choose a valid date on a device with Apple Health."]); return
        }
        let now = ISO8601DateFormatter().string(from: Date()), zone = calendar.timeZone.identifier
        let iso = ISO8601DateFormatter(), group = DispatchGroup()
        // All results are serialized on main to avoid concurrent dictionary mutation.
        var metrics: [String: [String: Any]] = [:]
        func metric(_ value: Double?, _ error: Error?) -> [String: Any] {
            ["value": value.map { $0 as Any } ?? NSNull(), "state": error != nil ? "error" : value == nil ? "no_data" : "ok",
             "sources": value == nil ? [] : ["Apple Health (aggregated)"], "observedAt": now,
             "message": value == nil ? "No data shared, or read access is off. Review the Health app." : ""]
        }
        for (key, identifier, unit) in quantities {
            guard let type = HKQuantityType.quantityType(forIdentifier: identifier) else { continue }
            group.enter()
            let predicate = HKQuery.predicateForSamples(withStart: start, end: min(end, Date()), options: [])
            let query = HKStatisticsQuery(quantityType: type, quantitySamplePredicate: predicate, options: .cumulativeSum) { _, stats, error in
                let value = stats?.sumQuantity()?.doubleValue(for: unit)
                DispatchQueue.main.async { metrics[key] = metric(value, error); group.leave() }
            }
            store.execute(query)
        }
        if let type = HKCategoryType.categoryType(forIdentifier: .sleepAnalysis) {
            group.enter()
            let predicate = HKQuery.predicateForSamples(withStart: sleepStart, end: min(noon, Date()), options: [])
            let query = HKSampleQuery(sampleType: type, predicate: predicate, limit: HKObjectQueryNoLimit, sortDescriptors: nil) { _, samples, error in
                // Union asleep intervals across sources/stages; do not count in-bed/awake twice.
                let intervals = (samples as? [HKCategorySample] ?? []).filter { [1, 3, 4, 5].contains($0.value) }.map { (max($0.startDate, sleepStart), min($0.endDate, min(noon, Date()))) }.filter { $0.1 > $0.0 }.sorted { $0.0 < $1.0 }
                var seconds = 0.0, right: Date?
                for (a, b) in intervals { let left = max(a, right ?? a); if b > left { seconds += b.timeIntervalSince(left) }; right = max(right ?? b, b) }
                DispatchQueue.main.async { metrics["sleep"] = metric(intervals.isEmpty ? nil : seconds / 60, error); group.leave() }
            }; store.execute(query)
        }
        group.notify(queue: .main) {
            if let active = metrics["active"]?["value"] as? Double, let basal = metrics["basal"]?["value"] as? Double {
                metrics["total"] = metric(active + basal, nil)
            } else {
                let failed = ["active", "basal"].contains { metrics[$0]?["state"] as? String == "error" }
                metrics["total"] = metric(nil, failed ? NSError(domain: "HealthRead", code: 1) : nil)
            }
            metrics.removeValue(forKey: "basal")
            for key in ["active", "total", "steps", "distance", "sleep"] where metrics[key] == nil { metrics[key] = metric(nil, nil) }
            completion(["day": day, "zone": zone, "readAt": now, "periodStart": iso.string(from: start), "periodEnd": iso.string(from: end), "sleepStart": iso.string(from: sleepStart), "sleepEnd": iso.string(from: noon), "metrics": metrics])
        }
    }
}
