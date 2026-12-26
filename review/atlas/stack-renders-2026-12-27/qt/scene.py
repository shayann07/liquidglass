"""Apache-2.0. Shows scene.qml in a window; with --grab FILE it saves the window's own frame and exits.

    python scene.py QT_PORT_DIR PLANET_PNG [--grab render.png]

QT_PORT_DIR is ports/qt of the repository, with the two shaders compiled by qsb (ports/qt/README.md).
"""
import sys
from pathlib import Path

import shiboken6
from PySide6.QtCore import QObject, QTimer, QUrl
from PySide6.QtGui import QGuiApplication
from PySide6.QtQml import QQmlApplicationEngine
from PySide6.QtQuick import QQuickWindow

port, planet = Path(sys.argv[1]).resolve(), Path(sys.argv[2]).resolve()
target = Path(sys.argv[sys.argv.index("--grab") + 1]) if "--grab" in sys.argv else None

app = QGuiApplication(sys.argv)
QQuickWindow.setTextRenderType(QQuickWindow.TextRenderType.CurveTextRendering)  # no colour fringes on glass
engine = QQmlApplicationEngine()
engine.addImportPath(str(port))
engine.rootContext().setContextProperty("planetSource", QUrl.fromLocalFile(str(planet)))
engine.load(QUrl.fromLocalFile(str(Path(__file__).resolve().parent / "scene.qml")))
if not engine.rootObjects():
    sys.exit("scene.qml did not load")
root = engine.rootObjects()[0]
window = shiboken6.wrapInstance(shiboken6.getCppPointer(root)[0], QQuickWindow)
glasses = [root.findChild(QObject, n) for n in ("card", "bar")]
frames = []


def difference(a, b, item):
    """Mean colour difference in levels under one glass, from every third pixel."""
    s = a.devicePixelRatio()
    x, y, w, h = (int(item.property(k) * s) for k in ("x", "y", "width", "height"))
    total = n = 0
    for j in range(y + 8, y + h - 8, 3):
        for i in range(x + 8, x + w - 8, 3):
            p, q = a.pixelColor(i, j), b.pixelColor(i, j)
            total += abs(p.red() - q.red()) + abs(p.green() - q.green()) + abs(p.blue() - q.blue())
            n += 3
    return total / n


def step():
    frames.append(window.grabWindow())
    if len(frames) == 1:  # the same scene without the glass, only for the check printed below
        for g in glasses:
            g.setProperty("visible", False)
        QTimer.singleShot(500, step)
        return
    frame, bare = frames
    frame.save(str(target))
    status = [g.property("shaderStatus") for g in glasses]
    print(f"{frame.width()}x{frame.height()} at scale {frame.devicePixelRatio()}, "
          f"{window.rendererInterface().graphicsApi().name}, shader status {status}, "
          f"glass changes the card by {difference(frame, bare, glasses[0]):.1f} and the bar by "
          f"{difference(frame, bare, glasses[1]):.1f} levels")
    app.exit(1 if 2 in status else 0)


if target:
    QTimer.singleShot(1500, step)
sys.exit(app.exec())
