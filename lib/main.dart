import 'dart:io';
import 'package:flutter/material.dart';
import 'package:file_picker/file_picker.dart';

void main() => runApp(const CleanerApp());

class CleanerApp extends StatelessWidget {
  const CleanerApp({super.key});
  @override
  Widget build(BuildContext context) => MaterialApp(
    debugShowCheckedModeBanner: false,
    title: 'SADEK CLEANER',
    theme: ThemeData(
      brightness: Brightness.dark,
      scaffoldBackgroundColor: const Color(0xFF080B12),
      colorScheme: ColorScheme.fromSeed(seedColor: const Color(0xFF53E4F4), brightness: Brightness.dark),
      useMaterial3: true,
    ),
    home: const CleanerPage(),
  );
}

class CleanerPage extends StatefulWidget {
  const CleanerPage({super.key});
  @override
  State<CleanerPage> createState() => _CleanerPageState();
}

class _CleanerPageState extends State<CleanerPage> {
  final List<PlatformFile> files = [];
  final Set<String> selected = {};
  bool loading = false;

  String sizeText(int n) {
    if (n < 1024) return '$n B';
    if (n < 1024 * 1024) return '${(n / 1024).toStringAsFixed(1)} KB';
    if (n < 1024 * 1024 * 1024) return '${(n / (1024 * 1024)).toStringAsFixed(1)} MB';
    return '${(n / (1024 * 1024 * 1024)).toStringAsFixed(2)} GB';
  }

  int get totalBytes => files.fold(0, (sum, f) => sum + f.size);

  Future<void> scanFiles() async {
    setState(() => loading = true);
    try {
      final result = await FilePicker.platform.pickFiles(
        allowMultiple: true,
        withData: false,
        type: FileType.any,
      );
      if (result != null && mounted) {
        setState(() {
          files
            ..clear()
            ..addAll(result.files);
          selected.clear();
        });
      }
    } catch (_) {
      if (mounted) message('ফাইল বাছাই করা যায়নি। আবার চেষ্টা করুন।');
    } finally {
      if (mounted) setState(() => loading = false);
    }
  }

  Future<void> deleteSelected() async {
    if (selected.isEmpty) {
      message('আগে ফাইল নির্বাচন করুন।');
      return;
    }
    final confirm = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('ফাইল মুছবেন?'),
        content: Text('${selected.length}টি নির্বাচিত ফাইল মুছে ফেলার চেষ্টা করা হবে।'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('বাতিল')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('মুছুন')),
        ],
      ),
    );
    if (confirm != true) return;

    int deleted = 0;
    for (final f in files.where((f) => selected.contains(f.path))) {
      final path = f.path;
      if (path == null) continue;
      try {
        final file = File(path);
        if (await file.exists()) {
          await file.delete();
          deleted++;
        }
      } catch (_) {
        // Android may block deletion for files selected through protected providers.
      }
    }
    if (!mounted) return;
    setState(() {
      files.removeWhere((f) => selected.contains(f.path));
      selected.clear();
    });
    message('$deletedটি ফাইল মুছে ফেলা হয়েছে। কিছু ফাইল Android অনুমতি চাইতে পারে।');
  }

  void message(String s) {
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(s)));
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('SADEK CLEANER', style: TextStyle(fontWeight: FontWeight.w900, letterSpacing: 1)),
        actions: [
          IconButton(onPressed: scanFiles, icon: const Icon(Icons.refresh), tooltip: 'ফাইল বাছাই'),
        ],
      ),
      body: SafeArea(
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            Container(
              padding: const EdgeInsets.all(22),
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(24),
                gradient: const LinearGradient(colors: [Color(0xFF16324A), Color(0xFF261D45)]),
                border: Border.all(color: const Color(0xFF53E4F4).withOpacity(.35)),
              ),
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                const Text('SELECTED FILES', style: TextStyle(color: Color(0xFF53E4F4), letterSpacing: 2, fontWeight: FontWeight.bold)),
                const SizedBox(height: 12),
                Text(sizeText(totalBytes), style: const TextStyle(fontSize: 34, fontWeight: FontWeight.w900)),
                const SizedBox(height: 4),
                Text('${files.length}টি ফাইল বিশ্লেষণ করা হয়েছে', style: const TextStyle(color: Colors.white70)),
                const SizedBox(height: 18),
                SizedBox(width: double.infinity, child: FilledButton.icon(
                  onPressed: loading ? null : scanFiles,
                  icon: const Icon(Icons.folder_open),
                  label: Text(loading ? 'অপেক্ষা করুন...' : 'ফাইল স্ক্যান করুন'),
                )),
              ]),
            ),
            const SizedBox(height: 22),
            Row(children: [
              const Expanded(child: Text('ফাইল তালিকা', style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold))),
              Text('${selected.length} নির্বাচিত', style: const TextStyle(color: Colors.white60)),
            ]),
            const SizedBox(height: 10),
            if (files.isEmpty)
              Container(
                padding: const EdgeInsets.all(24),
                decoration: BoxDecoration(color: const Color(0xFF121827), borderRadius: BorderRadius.circular(18)),
                child: const Column(children: [
                  Icon(Icons.folder_open, size: 38, color: Color(0xFF53E4F4)),
                  SizedBox(height: 10),
                  Text('এখনও কোনো ফাইল বাছাই করা হয়নি'),
                  SizedBox(height: 5),
                  Text('স্ক্যান বাটনে চাপ দিয়ে ফাইল নির্বাচন করুন।', textAlign: TextAlign.center, style: TextStyle(color: Colors.white60, fontSize: 12)),
                ]),
              )
            else
              ...files.map((f) {
                final key = f.path ?? f.name;
                return Card(
                  color: const Color(0xFF121827),
                  child: CheckboxListTile(
                    value: selected.contains(key),
                    onChanged: (v) => setState(() => v == true ? selected.add(key) : selected.remove(key)),
                    title: Text(f.name, maxLines: 1, overflow: TextOverflow.ellipsis),
                    subtitle: Text(sizeText(f.size), style: const TextStyle(color: Colors.white60)),
                    secondary: const Icon(Icons.insert_drive_file_outlined, color: Color(0xFF9B7BFF)),
                  ),
                );
              }),
            if (files.isNotEmpty) ...[
              const SizedBox(height: 12),
              SizedBox(width: double.infinity, child: FilledButton.icon(
                style: FilledButton.styleFrom(backgroundColor: const Color(0xFFB83A58)),
                onPressed: deleteSelected,
                icon: const Icon(Icons.delete_outline),
                label: Text('নির্বাচিত ফাইল মুছুন (${selected.length})'),
              )),
            ],
            const SizedBox(height: 18),
            const Text(
              'নোট: Android-এর সুরক্ষার কারণে সব ফাইল সরাসরি মুছতে নাও পারে। এই অ্যাপ অন্য অ্যাপের ব্যক্তিগত ডেটা বা ক্যাশ মুছে না।',
              style: TextStyle(color: Colors.white54, fontSize: 12, height: 1.5),
            ),
          ],
        ),
      ),
    );
  }
}
