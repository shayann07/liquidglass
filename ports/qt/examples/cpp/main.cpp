// Apache-2.0. The LiquidGlass Qt Quick example in C++.
//
//   liquidglass_example               open the window
//   liquidglass_example --grab FILE   save one picture of the window and exit
#include <QGuiApplication>
#include <QImage>
#include <QQmlApplicationEngine>
#include <QQuickWindow>
#include <QSurfaceFormat>
#include <QTimer>

int main(int argc, char *argv[])
{
#ifdef Q_OS_MACOS
    // Read when Qt Quick draws with OpenGL: macOS gives 2.1 unless asked, and the shaders need 3.3.
    QSurfaceFormat surface = QSurfaceFormat::defaultFormat();
    surface.setVersion(4, 1);
    surface.setProfile(QSurfaceFormat::CoreProfile);
    QSurfaceFormat::setDefaultFormat(surface);
#endif
    QGuiApplication app(argc, argv);
    QQmlApplicationEngine engine;
    engine.addImportPath(QStringLiteral("qrc:/liquidglass"));
    engine.load(QUrl(QStringLiteral("qrc:/liquidglass/examples/pyside/main.qml")));
    if (engine.rootObjects().isEmpty())
        return 1;

    const QStringList arguments = app.arguments();
    const qsizetype grab = arguments.indexOf(QStringLiteral("--grab"));
    if (grab >= 0) {
        auto *window = qobject_cast<QQuickWindow *>(engine.rootObjects().constFirst());
        if (!window || grab + 1 >= arguments.size())
            return 2;
        // The glass needs a few frames: its first one has no picture of the page yet.
        QTimer::singleShot(1500, window, [window, file = arguments.at(grab + 1)] {
            QCoreApplication::exit(window->grabWindow().save(file) ? 0 : 3);
        });
    }
    return app.exec();
}
