import ActivityKit
import AppIntents
import SwiftUI
import WidgetKit

@main
struct TrailSenseWidgets: WidgetBundle {
    var body: some Widget {
        BacktrackWidget()
        MarkSpotControl()
        BacktrackControl()
    }
}

struct BacktrackWidget: Widget {
    var body: some WidgetConfiguration {
        ActivityConfiguration(for: BacktrackAttributes.self) { context in
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    Label("Backtrack", systemImage: "location.fill").font(.headline)
                    Spacer()
                    Text(context.attributes.startedAt, style: .timer).monospacedDigit()
                        .multilineTextAlignment(.trailing)
                }
                BacktrackProgress(state: context.state)
                BacktrackActions()
            }
            .padding()
            .widgetURL(URL(string: "trailsense://backtrack"))
        } dynamicIsland: { context in
            DynamicIsland {
                DynamicIslandExpandedRegion(.leading) {
                    Label("Backtrack", systemImage: "location.fill")
                }
                DynamicIslandExpandedRegion(.trailing) {
                    Text(context.attributes.startedAt, style: .timer).monospacedDigit()
                }
                DynamicIslandExpandedRegion(.bottom) {
                    VStack(alignment: .leading) {
                        BacktrackProgress(state: context.state)
                        BacktrackActions()
                    }
                }
            } compactLeading: {
                Image(systemName: "location.fill")
            } compactTrailing: {
                Text(context.attributes.startedAt, style: .timer).monospacedDigit()
            } minimal: {
                Image(systemName: "location.fill")
            }
            .widgetURL(URL(string: "trailsense://backtrack"))
        }
    }
}

private struct BacktrackProgress: View {
    let state: BacktrackAttributes.ContentState

    var body: some View {
        HStack {
            if let distance = state.distance {
                Label(distance, systemImage: "point.topleft.down.to.point.bottomright.curvepath")
                    .accessibilityLabel("Distance: \(distance)")
            } else {
                Text("Waiting for a location")
            }
            if let elevation = state.elevation {
                Label(elevation, systemImage: "mountain.2")
                    .accessibilityLabel("Elevation: \(elevation)")
            }
        }
        .font(.subheadline.monospacedDigit())
    }
}

private struct BacktrackActions: View {
    var body: some View {
        HStack(spacing: 20) {
            Button(intent: SaveSpotIntent()) {
                Label("Mark spot", systemImage: "mappin").frame(minWidth: 44, minHeight: 44)
            }
            Button(intent: StopBacktrackIntent()) {
                Label("Stop", systemImage: "stop.fill").frame(minWidth: 44, minHeight: 44)
            }
        }
    }
}

struct MarkSpotControl: ControlWidget {
    var body: some ControlWidgetConfiguration {
        StaticControlConfiguration(kind: "com.kylecorry.trailsense.mark-spot") {
            ControlWidgetButton(action: SaveSpotIntent()) { Label("Mark Spot", systemImage: "mappin") }
        }.displayName("Mark Spot").description("Save a place using your current location.")
    }
}

struct BacktrackControl: ControlWidget {
    var body: some ControlWidgetConfiguration {
        StaticControlConfiguration(kind: "com.kylecorry.trailsense.backtrack") {
            ControlWidgetButton(action: StartBacktrackIntent()) { Label("Start Backtrack", systemImage: "location.fill") }
        }.displayName("Start Backtrack").description("Start recording your path in Trail Sense.")
    }
}
