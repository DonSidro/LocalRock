import UIKit
import ComposeApp

/// Hosts the Compose UI and tells it what iOS 27.1 reports about iPhone Duo that Compose Multiplatform
/// does not expose yet: the hinge (panes meet there; laptop pose puts controls below it), what covers
/// the window (the side rail starts below the outer camera and vertical status bar) and the edge
/// the system's vertical bar is on. The shared code reads it all from `ReservedAreas`.
final class DuoHostController: UIViewController {
    private let content: UIViewController
    private var poll: Timer?

    init(content: UIViewController) {
        self.content = content
        super.init(nibName: nil, bundle: nil)
    }

    required init?(coder: NSCoder) {
        fatalError("init(coder:) is not used")
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        addChild(content)
        content.view.frame = view.bounds
        content.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(content.view)
        content.didMove(toParent: self)
    }

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        if #available(iOS 27.1, *) {
            // shortcut: polls four times a second because no source confirms which callback fires when
            // the fold's angle changes; switch to that callback once it is confirmed on a device.
            poll = Timer.scheduledTimer(withTimeInterval: 0.25, repeats: true) { [weak self] _ in
                self?.publishFold()
            }
        }
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        poll?.invalidate()
        poll = nil
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        publishFold()
    }

    // Status bar and gestures stay the Compose controller's decision, as before it was wrapped.
    override var childForStatusBarStyle: UIViewController? { content }
    override var childForStatusBarHidden: UIViewController? { content }
    override var childForHomeIndicatorAutoHidden: UIViewController? { content }
    override var childForScreenEdgesDeferringSystemGestures: UIViewController? { content }

    /// Frames are in the Compose view's points, which are the shared code's dp, and already include
    /// the margin to keep from them. The hinge is published flat too (inactive), so panes can meet there.
    private func publishFold() {
        let areas = ReservedAreas.shared
        guard #available(iOS 27.1, *) else {
            areas.clearHinge()
            return
        }
        let view = content.view!
        let hinges = view.reservedRegions(kind: .division, options: .includeInactive)
        if let hinge = hinges.first(where: { $0.isActive }) ?? hinges.first {
            let f = hinge.frame
            areas.setHinge(x: f.minX, y: f.minY, width: f.width, height: f.height, folded: hinge.isActive)
        } else {
            areas.clearHinge()
        }
        areas.setOcclusions(frames: view.reservedRegions(kind: .occlusion).filter { $0.isActive }.map {
            ReservedFrame(x: $0.frame.minX, y: $0.frame.minY, width: $0.frame.width, height: $0.frame.height)
        })
        areas.setBarAtStart(atStart: traitCollection.verticalBarEdge == .leading)
    }
}
