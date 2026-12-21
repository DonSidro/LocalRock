import UIKit
import ComposeApp

/// Hosts the Compose UI and tells it what iOS 27.1 reports about iPhone Duo that Compose Multiplatform
/// does not expose yet: the hinge (panes meet there; laptop pose puts controls below it), what covers
/// the window (the side rail starts below the outer camera and vertical status bar) and the edge
/// the system's vertical bar is on. The shared code reads it all from `ReservedAreas`.
final class DuoHostController: UIViewController {
    private let content: UIViewController
    private var verticalGuide: UILayoutGuide?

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
        #if compiler(>=6.4) && !targetEnvironment(macCatalyst)
        if #available(iOS 27.1, *) {
            updateBarGuide()
            registerForTraitChanges(UITraitCollection.systemTraitsAffectingVerticalBarEdge) {
                (self: Self, _) in
                self.updateBarGuide()
            }
            // A pose change can leave the window size unchanged.
            view.addInteraction(UIHingeInteraction { [weak self] _, _ in
                self?.view.setNeedsLayout()
            })
        }
        #endif
    }

    #if compiler(>=6.4) && !targetEnvironment(macCatalyst)
    @available(iOS 27.1, *)
    private func updateBarGuide() {
        let edge: NSDirectionalRectEdge
        switch traitCollection.verticalBarEdge {
        case .leading: edge = .leading
        case .trailing: edge = .trailing
        default:
            verticalGuide = nil
            view.setNeedsLayout()
            return
        }
        verticalGuide = content.view.layoutGuide(for: .bar(onEdge: edge))
        view.setNeedsLayout()
    }
    #endif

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
        #if compiler(>=6.4) && !targetEnvironment(macCatalyst)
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
        let frame = verticalGuide?.layoutFrame ?? .zero
        areas.setBar(vertical: verticalGuide != nil, atStart: traitCollection.verticalBarEdge == .leading,
                     x: frame.minX, y: frame.minY, width: frame.width, height: frame.height)
        #endif
    }
}
