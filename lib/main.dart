import 'package:flutter/material.dart';

void main() => runApp(const DeltaHelperApp());

class DeltaHelperApp extends StatelessWidget {
  const DeltaHelperApp({super.key});
  @override
  Widget build(BuildContext context) => MaterialApp(
    debugShowCheckedModeBanner: false,
    title: 'Delta Helper',
    theme: ThemeData.dark().copyWith(
      scaffoldBackgroundColor: const Color(0xFF0D1110),
      colorScheme: const ColorScheme.dark(primary: Color(0xFF35C6A2)),
    ),
    home: const HomePage(),
  );
}

class HomePage extends StatefulWidget {
  const HomePage({super.key});
  @override
  State<HomePage> createState() => _HomePageState();
}

class _HomePageState extends State<HomePage> {
  bool menuOn = false;
  double opacity = 0.92;
  Offset menuPosition = const Offset(24, 190);

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        backgroundColor: const Color(0xFF101816),
        title: const Text('DELTA HELPER', style: TextStyle(fontWeight: FontWeight.bold, letterSpacing: 1.2)),
        centerTitle: true,
      ),
      body: Stack(children: [
        Padding(
          padding: const EdgeInsets.all(22),
          child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            const SizedBox(height: 18),
            const Text('CÔNG CỤ TIỆN ÍCH', style: TextStyle(fontSize: 20, fontWeight: FontWeight.bold)),
            const SizedBox(height: 8),
            const Text('Menu mẫu có thể bật/tắt, kéo thả và chỉnh độ trong suốt.' , style: TextStyle(color: Colors.white70)),
            const SizedBox(height: 28),
            FilledButton.icon(
              onPressed: () => setState(() => menuOn = !menuOn),
              icon: Icon(menuOn ? Icons.visibility_off : Icons.visibility),
              label: Text(menuOn ? 'TẮT MENU' : 'BẬT MENU'),
              style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(54), backgroundColor: const Color(0xFF238F77)),
            ),
            const SizedBox(height: 22),
            Text('Độ trong suốt: ${(opacity * 100).round()}%'),
            Slider(value: opacity, min: 0.35, max: 1, onChanged: (v) => setState(() => opacity = v)),
            const SizedBox(height: 12),
            const Text('Lưu ý', style: TextStyle(fontWeight: FontWeight.bold, color: Color(0xFF35C6A2))),
            const SizedBox(height: 6),
            const Text('Đây là tiện ích giao diện độc lập. Ứng dụng không đọc màn hình game, không can thiệp dữ liệu và không cung cấp ESP hoặc tự động ngắm.', style: TextStyle(color: Colors.white70, height: 1.4)),
          ]),
        ),
        if (menuOn)
          Positioned(
            left: menuPosition.dx,
            top: menuPosition.dy,
            child: GestureDetector(
              onPanUpdate: (d) => setState(() => menuPosition += d.delta),
              child: Opacity(
                opacity: opacity,
                child: Container(
                  width: 238,
                  padding: const EdgeInsets.all(15),
                  decoration: BoxDecoration(color: const Color(0xFF17231F), borderRadius: BorderRadius.circular(14), border: Border.all(color: const Color(0xFF35C6A2), width: 1.2), boxShadow: const [BoxShadow(color: Colors.black54, blurRadius: 16)]),
                  child: const Column(crossAxisAlignment: CrossAxisAlignment.start, mainAxisSize: MainAxisSize.min, children: [
                    Text('DELTA HELPER', style: TextStyle(color: Color(0xFF58DDB8), fontWeight: FontWeight.bold)),
                    SizedBox(height: 10),
                    Text('MENU ĐANG BẬT\n\n• Tiện ích giao diện\n• Kéo tiêu đề để di chuyển', style: TextStyle(height: 1.35)),
                  ]),
                ),
              ),
            ),
          ),
      ]),
    );
  }
}
