import AppKit
import CoreBluetooth
import SwiftUI
import UserNotifications

private let droidPadService = CBUUID(string: "1ED90097-E538-4799-99A5-DC9F5282A6A8")

private func openBluetoothSettings() {
    if let url = URL(string: "x-apple.systempreferences:com.apple.BluetoothSettings") {
        NSWorkspace.shared.open(url)
    }
}

final class Discovery: NSObject, ObservableObject, CBCentralManagerDelegate, UNUserNotificationCenterDelegate {
    @Published private(set) var listening = false
    @Published private(set) var status = "Start listening, then tap Pair with Mac in DroidPad on your phone."
    @Published private(set) var notificationNote = ""
    private var radio: CBCentralManager?
    private var lastSeen = [UUID: Date]()
    private let notifications = UNUserNotificationCenter.current()
    private let category = "DROIDPAD_NEARBY"

    override init() {
        super.init()
        notifications.delegate = self
        let settings = UNNotificationAction(identifier: "OPEN_BLUETOOTH", title: "Open Bluetooth Settings", options: [.foreground])
        notifications.setNotificationCategories([UNNotificationCategory(identifier: category, actions: [settings], intentIdentifiers: [], options: [])])
    }

    func start() {
        guard !listening else { return }
        listening = true
        status = "Checking Bluetooth…"
        notifications.requestAuthorization(options: [.alert]) { [weak self] _, _ in
            self?.refreshNotificationStatus()
        }
        if let radio { updateScan(radio) }
        else { radio = CBCentralManager(delegate: self, queue: .main) }
    }

    func refreshNotificationStatus() {
        notifications.getNotificationSettings { [weak self] settings in
            DispatchQueue.main.async {
                self?.notificationNote = settings.authorizationStatus == .denied
                    ? "To see banners, allow DroidPad Nearby in System Settings → Notifications." : ""
            }
        }
    }

    func stop() {
        listening = false
        radio?.stopScan()
        lastSeen.removeAll()
        status = "Listening paused."
    }

    func centralManagerDidUpdateState(_ central: CBCentralManager) {
        if listening { updateScan(central) }
    }

    private func updateScan(_ central: CBCentralManager) {
        switch central.state {
        case .poweredOn:
            status = "Listening. Start pairing in DroidPad on your phone."
            central.scanForPeripherals(withServices: [droidPadService], options: [CBCentralManagerScanOptionAllowDuplicatesKey: true])
        case .poweredOff: status = "Turn on Bluetooth on this Mac to listen."
        case .unauthorized: status = "Allow DroidPad Nearby in System Settings → Privacy & Security → Bluetooth."
        case .unsupported: status = "This Mac does not support Bluetooth Low Energy discovery."
        default: status = "Waiting for Bluetooth…"
        }
    }

    func centralManager(_ central: CBCentralManager, didDiscover peripheral: CBPeripheral,
                        advertisementData: [String: Any], rssi RSSI: NSNumber) {
        guard listening else { return }
        let now = Date()
        // An uninterrupted advertisement is one encounter, even if the radio delivers it repeatedly.
        lastSeen = lastSeen.filter { now.timeIntervalSince($0.value) < 30 }
        let isNew = lastSeen.updateValue(now, forKey: peripheral.identifier) == nil
        guard isNew else { return }
        status = "DroidPad found. Select your phone in Bluetooth Settings to connect."
        let content = UNMutableNotificationContent()
        content.title = "DroidPad is nearby"
        content.body = "Your phone is ready to use as a trackpad. Open Bluetooth Settings to pair."
        content.categoryIdentifier = category
        let request = UNNotificationRequest(identifier: "nearby-" + peripheral.identifier.uuidString, content: content, trigger: nil)
        notifications.add(request) { [weak self] error in
            if error != nil { self?.refreshNotificationStatus() }
        }
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification,
                                withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void) {
        completionHandler([.banner, .list])
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse,
                                withCompletionHandler completionHandler: @escaping () -> Void) {
        if [UNNotificationDefaultActionIdentifier, "OPEN_BLUETOOTH"].contains(response.actionIdentifier) {
            DispatchQueue.main.async { openBluetoothSettings() }
        }
        completionHandler()
    }
}

private struct CompanionWindow: View {
    @ObservedObject var discovery: Discovery

    var body: some View {
        VStack(alignment: .leading, spacing: 18) {
            Label("DroidPad Nearby", systemImage: "computermouse").font(.title2.bold())
            Text(discovery.status).fixedSize(horizontal: false, vertical: true)
            if !discovery.notificationNote.isEmpty {
                Text(discovery.notificationNote).font(.callout).foregroundStyle(.secondary)
            }
            HStack(spacing: 12) {
                Button(discovery.listening ? "Stop listening" : "Start listening") {
                    if discovery.listening { discovery.stop() } else { discovery.start() }
                }.buttonStyle(.borderedProminent)
                Button("Open Bluetooth Settings", action: openBluetoothSettings)
            }
        }
        .padding(26)
        .frame(width: 400, alignment: .leading)
        .onReceive(NotificationCenter.default.publisher(for: NSApplication.didBecomeActiveNotification)) { _ in
            discovery.refreshNotificationStatus()
        }
    }
}

@main
struct DroidPadNearbyApp: App {
    @StateObject private var discovery = Discovery()

    var body: some Scene {
        Window("DroidPad Nearby", id: "nearby") {
            CompanionWindow(discovery: discovery)
        }.windowResizability(.contentSize)
    }
}
