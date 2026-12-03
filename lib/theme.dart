import 'package:flutter/foundation.dart' show defaultTargetPlatform, TargetPlatform;
import 'package:flutter/material.dart';
import 'accent.dart';
import 'package:flutter/cupertino.dart' show CupertinoPageTransitionsBuilder;

/// Colors measured from the real app's screenshots (dark theme).
class C {
  static const bg = Color(0xFF111111);
  static const card = Color(0xFF1C1C1E);
  static const sheet = Color(0xFF262626);
  static const field = Color(0xFF1A1A1A);
  static const line = Color(0xFF262626);
  static Color get teal => Accent.i.base;
  static Color get tealBtn => Accent.i.base;
  static Color get tealDeep => Accent.i.deep;
  static Color get tealDim => Accent.i.dim;
  static Color get onTeal => Accent.i.on;
  static const muted = Color(0xFF8F8F94);
  static const red = Color(0xFFF0483E);
  static const text = Color(0xFFE7EAEF);
}

/// The code screens' accent. It follows the theme color picked in Appearance (Neutral is the default, which looks
/// the same as before: light ink on the dark surfaces, dark text on top of it).
class Mono {
  static Color get base => Accent.i.base;
  static Color get on => Accent.i.on;
  /// A soft filled background (selected chips, toggles): the accent mixed far into the dark surface.
  static Color get deep => Color.lerp(const Color(0xFF111111), Accent.i.base, .12)!;
}

/// One place that sets the type scale: slightly smaller than the raw sizes, with Apple's own
/// San Francisco tracking per size so text looks like iOS.
const _typeScale = .92;

/// On iPhone the real system font (San Francisco) is used. Android can't legally ship SF, so there
/// it uses Inter (the closest match, drawn after SF) with SF's exact tracking and line height.
bool get _isIos => defaultTargetPlatform == TargetPlatform.iOS;

/// SF Pro tracking in logical px by point size (Apple's published values, interpolated).
double _sfTracking(double size) {
  final t = <double, double>{
    10: .12, 11: .06, 12: 0, 13: -.08, 14: -.15, 15: -.24, 16: -.32, 17: -.41,
    18: -.43, 20: -.45, 22: -.26, 24: -.2, 28: .36, 34: .38,
  };
  final ks = t.keys.toList();
  if (size <= ks.first) return t[ks.first]!;
  if (size >= ks.last) return t[ks.last]!;
  for (var i = 1; i < ks.length; i++) {
    if (size <= ks[i]) {
      final a = ks[i - 1], b = ks[i];
      return t[a]! + (t[b]! - t[a]!) * ((size - a) / (b - a));
    }
  }
  return 0;
}

final Map<int, TextStyle> _styleCache = {};
TextStyle inter(double size, {FontWeight w = FontWeight.w400, Color c = C.text, double? h}) {
  // Built once per distinct style and reused: looking the font up on every rebuild is slow on weak phones.
  final key = Object.hash(size, w.index, c.value, h);
  return _styleCache[key] ??= _build(size, w, c, h);
}

TextStyle _build(double size, FontWeight w, Color c, double? h) {
  // Source Sans 3 runs a little smaller than Inter at the same point size, so it is scaled up a touch.
  final fs = (size * _typeScale * 1.07 * 2).round() / 2;
  // Bundled in the app (assets/fonts), so the text never changes to another font while a download is pending.
  // Inter fills in letters Source Sans does not have.
  return TextStyle(
    fontFamily: 'SourceSans3',
    fontFamilyFallback: const ['Inter'],
    fontSize: fs, fontWeight: w, color: c, height: h ?? 1.28, letterSpacing: 0,
  );
}

/// Screen and section titles: the same iOS-style font as everything else, just heavier and tighter.
TextStyle heading(double size, {FontWeight w = FontWeight.w700, Color c = C.text, double? h}) => inter(size, w: w, c: c, h: h ?? 1.15);

ThemeData buildTheme() => ThemeData.dark().copyWith(
      useMaterial3: true,
      scaffoldBackgroundColor: C.bg,
      colorScheme: ColorScheme.dark(primary: C.teal, onPrimary: C.onTeal, secondary: C.teal, surface: C.card, onSurface: C.text),
      splashFactory: NoSplash.splashFactory,
      pageTransitionsTheme: const PageTransitionsTheme(builders: {
        TargetPlatform.android: CupertinoPageTransitionsBuilder(),
        TargetPlatform.iOS: CupertinoPageTransitionsBuilder(),
      }),
      highlightColor: Colors.transparent,
      textTheme: ThemeData.dark().textTheme.apply(fontFamily: 'SourceSans3'),
      // Material 3 structure with iOS 27 touches: hairline dividers, big rounded sheets, floating pill snackbars.
      dividerTheme: const DividerThemeData(color: Color(0x1AFFFFFF), thickness: .5, space: .5),
      bottomSheetTheme: const BottomSheetThemeData(
        backgroundColor: C.card,
        surfaceTintColor: Colors.transparent,
        showDragHandle: true,
        dragHandleColor: Color(0x33FFFFFF),
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.vertical(top: Radius.circular(28))),
      ),
      snackBarTheme: SnackBarThemeData(
        behavior: SnackBarBehavior.floating,
        backgroundColor: const Color(0xFF2C2C2E),
        contentTextStyle: inter(14, c: C.text),
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      ),
      sliderTheme: SliderThemeData(activeTrackColor: C.teal, thumbColor: C.teal, inactiveTrackColor: const Color(0x33FFFFFF)),
      progressIndicatorTheme: ProgressIndicatorThemeData(color: C.teal, linearTrackColor: const Color(0x1FFFFFFF)),
      textSelectionTheme: TextSelectionThemeData(cursorColor: C.teal, selectionColor: C.teal.withOpacity(.3), selectionHandleColor: C.teal),
    );
