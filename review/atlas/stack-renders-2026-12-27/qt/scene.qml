// Apache-2.0. Uranus under LiquidGlass: a dark card and a dark bar, both GlassSurface, over one Image.
import QtQuick
import QtQuick.Shapes
import LiquidGlass

Window {
    id: window
    width: 1024
    height: 720
    visible: true
    color: "#05060b"
    title: "LiquidGlass for Qt Quick"

    readonly property color ink: "#f6efe6"
    readonly property color quiet: "#b9aea2"
    readonly property color accent: "#8feee6"
    readonly property string face: "Segoe UI Variable Display"
    readonly property string smallFace: "Segoe UI Variable Text"
    readonly property int margin: 48

    // What the glass refracts: the ground, the planet and the title. The glass sits beside it, never in it.
    Item {
        id: page
        objectName: "page"
        anchors.fill: parent
        Rectangle { anchors.fill: parent; color: window.color }
        Image {
            objectName: "planet"
            x: 304; y: 20; width: 840; height: 840
            rotation: 40   // daylight from above, night toward the bar
            source: planetSource
            asynchronous: false
            mipmap: true
        }
        Text {
            id: name
            x: window.margin - 4; y: 30
            text: "Uranus"; color: window.ink
            font { family: window.face; pixelSize: 84; weight: Font.Bold; letterSpacing: -2 }
        }
        Text {
            x: window.margin; anchors.top: name.bottom; anchors.topMargin: -4
            text: "Seventh from the Sun"; color: window.quiet
            font { family: window.smallFace; pixelSize: 21 }
        }
    }

    GlassSurface {
        objectName: "card"
        backdrop: page
        backdropColor: window.color
        x: window.margin; y: 352; width: 440; height: 124
        radius: 28
        dark: true
        Column {
            x: 28; anchors.verticalCenter: parent.verticalCenter; spacing: 4
            Text {
                text: "Rolls on its side"; color: window.ink
                font { family: window.face; pixelSize: 28; weight: Font.Bold }
            }
            Text {
                text: "Its axis leans 98 degrees"; color: "#e4ddd4"
                font { family: window.smallFace; pixelSize: 18 }
            }
        }
    }

    GlassSurface {
        id: bar
        objectName: "bar"
        backdrop: page
        backdropColor: window.color
        width: 400; height: 72
        x: (parent.width - width) / 2; y: parent.height - height - window.margin
        radius: height / 2
        dark: true
        tintAmount: 80   // the bar's labels stand on daylight: a deeper tint than the default 50
        Row {
            anchors { fill: parent; leftMargin: 12; rightMargin: 12 }
            Repeater {
                model: [
                    { label: "Planets", path: "M12 6.5a5.5 5.5 0 1 0 0 11a5.5 5.5 0 1 0 0 -11M7.1 14.4C3.6 16.9 1.6 19 2.2 19.9C3.2 21.3 9 18.6 14.6 14.2C19.6 10.2 22.7 5.700 21.8 4.300C21.2 3.400 18.6 4.600 15.6 7.700" },
                    { label: "Moons", path: "M20.5 14.2A8.700 8.700 0 1 1 9.800 3.500A7 7 0 0 0 20.5 14.2Z" },
                    { label: "Saved", path: "M6.500 4.500a1.500 1.500 0 0 1 1.500 -1.500h8a1.500 1.500 0 0 1 1.500 1.500v16l-5.500 -4l-5.500 4z" }
                ]
                Item {
                    id: tab
                    required property var modelData
                    required property int index
                    readonly property color colour: index === 0 ? window.accent : "white"
                    width: parent.width / 3; height: parent.height
                    Shape {
                        x: (parent.width - 24) / 2; y: 12; width: 24; height: 24
                        preferredRendererType: Shape.CurveRenderer
                        ShapePath {
                            strokeColor: tab.colour; strokeWidth: 1.8; fillColor: "transparent"
                            capStyle: ShapePath.RoundCap; joinStyle: ShapePath.RoundJoin
                            PathSvg { path: tab.modelData.path }
                        }
                    }
                    Text {
                        anchors.horizontalCenter: parent.horizontalCenter; y: 40
                        text: tab.modelData.label; color: tab.colour
                        font { family: window.smallFace; pixelSize: 14; weight: Font.DemiBold }
                    }
                }
            }
        }
    }
}
