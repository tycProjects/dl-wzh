import 'package:flutter/material.dart' hide Text;
import '../theme.dart';
import '../quick/aapt_build.dart';
import '../termux/gradle_setup.dart';

enum _Phase { idle, checking, build, gradle, ready, error }

/// Downloads the build resources (android.jar) and then the Gradle resources on its own, as soon as the
/// Resources row is first shown in the menu. Runs once per app start; the card shows progress and a
/// "Retry" tap when something fails. Gradle is skipped quietly when Termux is not set up on the phone.
class ResourcesDownloader extends ChangeNotifier {
  ResourcesDownloader._();
  static final i = ResourcesDownloader._();

  _Phase phase = _Phase.idle;
  double? progress; // 0..1, null = unknown size
  String step = '';
  String? error;
  bool gradleSkipped = false;
  bool _running = false;

  void _set(_Phase p, {double? pr, String? st, String? err}) {
    phase = p;
    progress = pr;
    if (st != null) step = st;
    error = err;
    notifyListeners();
  }

  /// Safe to call every time the card appears: does nothing while running or once everything is ready.
  Future<void> start() async {
    if (_running || phase == _Phase.ready) return;
    _running = true;
    gradleSkipped = false;
    try {
      _set(_Phase.checking, st: 'Checking');
      if (!await androidJarReady()) {
        _set(_Phase.build, st: 'Build resources');
        var last = 0;
        await androidJarPath(onProgress: (got, total) {
          final now = DateTime.now().millisecondsSinceEpoch;
          if (now - last < 150 && got != total) return;
          last = now;
          phase = _Phase.build;
          progress = (total != null && total > 0) ? (got / total).clamp(0.0, 1.0) : null;
          notifyListeners();
        });
      }
      _set(_Phase.gradle, st: 'Gradle resources');
      final g = await GradleSetup.install(onStep: (s) {
        step = s;
        notifyListeners();
      });
      if (g == 'skip') {
        gradleSkipped = true;
      } else if (g != null) {
        _set(_Phase.error, err: g);
        return;
      }
      _set(_Phase.ready);
    } catch (e) {
      _set(_Phase.error, err: '$e'.replaceFirst('Exception: ', ''));
    } finally {
      _running = false;
    }
  }

  void retry() {
    if (_running) return;
    phase = _Phase.idle;
    start();
  }
}

extension ResourcesLabels on ResourcesDownloader {
  /// The status line shown under the menu row's title.
  String get rowValue {
    switch (phase) {
      case _Phase.idle:
      case _Phase.checking:
        return 'Checking\u2026';
      case _Phase.build:
        final p = progress;
        return p == null ? 'Downloading\u2026' : 'Downloading ${(p * 100).round()}%';
      case _Phase.gradle:
        return 'Installing Gradle\u2026';
      case _Phase.ready:
        return 'Ready';
      case _Phase.error:
        return 'Failed \u00B7 tap to retry';
    }
  }

  bool get isWorking => phase == _Phase.idle || phase == _Phase.checking || phase == _Phase.build || phase == _Phase.gradle;
  bool get isFailed => phase == _Phase.error;
  bool get isReady => phase == _Phase.ready;
}

/// Put anywhere in the menu: starts the downloads as soon as it is first shown. Draws nothing.
class ResourcesStarter extends StatefulWidget {
  const ResourcesStarter({super.key});
  @override
  State<ResourcesStarter> createState() => _ResourcesStarterState();
}

class _ResourcesStarterState extends State<ResourcesStarter> {
  @override
  void initState() {
    super.initState();
    ResourcesDownloader.i.start();
  }

  @override
  Widget build(BuildContext context) => const SizedBox.shrink();
}

/// The thin progress line drawn inside the Resources row's box, along its bottom edge, only while something
/// downloads (indeterminate when the size is unknown). Put it in a Stack on top of the row.
class ResourcesHairline extends StatelessWidget {
  const ResourcesHairline({super.key});
  @override
  Widget build(BuildContext context) => AnimatedBuilder(
        animation: ResourcesDownloader.i,
        builder: (context, _) {
          final d = ResourcesDownloader.i;
          return Positioned(
            left: 16,
            right: 16,
            bottom: 12,
            child: IgnorePointer(
              child: AnimatedOpacity(
                opacity: d.isWorking ? 1 : 0,
                duration: const Duration(milliseconds: 250),
                child: ClipRRect(
                  borderRadius: BorderRadius.circular(1),
                  child: LinearProgressIndicator(
                    value: d.phase == _Phase.build ? d.progress : null,
                    minHeight: 2,
                    color: C.teal,
                    backgroundColor: const Color(0x1FFFFFFF),
                  ),
                ),
              ),
            ),
          );
        },
      );
}
