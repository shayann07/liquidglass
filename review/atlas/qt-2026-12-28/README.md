# Qt Quick: 28 December 2026

![The PySide6 example: a glass card, and a glass bar over row 8 of a list](example.webp)

*Our render: [`ports/qt/examples/pyside/main.py --grab`](../../../ports/qt/examples/pyside/main.py) at 1f251a78 on Windows 11, Qt 6.12.1, Direct3D 11, a
laptop with Intel UHD Graphics and an RTX 3050 (which of the two drew was not noted), `QQuickWindow.grabWindow`. The shaders were compiled by `qsb` 6.12.1 with the options in the
[port's README](../../../ports/qt/README.md).*

The example's bar was dark until this day. Its white labels were hard to read over a light list, so it is light now. The checks of the dark bar
stay and run on [the same page with `dark: true`](example-dark-bar.webp), and one for the light bar was added. All 11 passed in this run.

Enlarged, large letters under the bar show a second, faint edge. The material shows a little of the sharp page beside its blurred tone; not
compared with an iPhone here.

`docs/assets/stacks/qt.webp` was drawn anew on the same day and machine, from [this scene](../stack-renders-2026-12-27/qt/scene.qml): the bar's faint grid is gone since the
wide tone reads smaller copies of the page.
