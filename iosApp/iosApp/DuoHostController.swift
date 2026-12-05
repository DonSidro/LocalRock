import UIKit
import ComposeApp

/// Hosts the Compose UI and tells it where iPhone Duo's fold is while the phone is partly folded,
/// using iOS 27.1's reserved regions. Compose Multiplatform has no API for this yet, so the shared
/// code reads it from `ReservedAreas` (book pose: panes meet at the fold; laptop pose: controls
/// move below it; dialogs move off it).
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

    /// The active division region is the hinge; its frame already includes the margin to keep from it.
    /// Frames are in the Compose view's points, which are the shared code's dp.
    private func publishFold() {
        let areas = ReservedAreas.shared
        if #available(iOS 27.1, *) {
            if let fold = content.view.reservedRegions(kind: .division).first(where: { $0.isActive }) {
                let frame = fold.frame
                areas.setFold(
                    x: Double(frame.minX),
                    y: Double(frame.minY),
                    width: Double(frame.width),
                    height: Double(frame.height)
                )
                return
            }
        }
        areas.clearFold()
    }
}
