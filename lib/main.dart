import 'dart:io';
import 'dart:math' as math;
import 'package:crypto/crypto.dart';
import 'package:file_picker/file_picker.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

void main() => runApp(const SadekCleanerApp());

const _channel = MethodChannel('sadek.cleaner/storage');
const _bg = Color(0xFF080B12);
const _panel = Color(0xFF121827);
const _cyan = Color(0xFF53E4F4);
const _purple = Color(0xFF9B7BFF);

class SadekCleanerApp extends StatelessWidget {
  const SadekCleanerApp({super.key});
  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      debugShowCheckedModeBanner: false,
      title: 'SADEK STORAGE CLEANER',
      theme: ThemeData(
        brightness: Brightness.dark,
        scaffoldBackgroundColor: _bg,
        colorScheme: const ColorScheme.dark(primary: _cyan, secondary: _purple),
        useMaterial3: true,
        fontFamily: 'Roboto',
      ),
      home: const CleanerHome(),
    );
  }
}

class PickedItem {
  PickedItem(this.file, this.size, this.hash);
  final File file;
  final int size;
  final String hash;
  String get path => file.path;
  String get name => path.split(Platform.pathSeparator).last;
}

class CleanerHome extends StatefulWidget {
  const CleanerHome({super.key});
  @override
  State<CleanerHome> createState() => _CleanerHomeState();
}

class _CleanerHomeState extends State<CleanerHome> {
  int _total = 0;
  int _free = 0;
  bool _loading = false;
  bool _scanned = false;
  final List<PickedItem> _items = [];
  final Set<String> _selected = {};
  String _filter = 'All';

  int get _used => math.max(0, _total - _free);
  List<PickedItem> get _visibleItems {
    final sorted = [..._items]..sort((a, b) => b.size.compareTo(a.size));
    if (_filter == 'Large') return sorted.where((e) => e.size >= 50 * 1024 * 1024).toList();
    if (_filter == 'Duplicates') {
      final counts = <String, int>{};
      for (final e in sorted) { counts[e.hash] = (counts[e.hash] ?? 0) + 1; }
      return sorted.where((e) => (counts[e.hash] ?? 0) > 1).toList();
    }
    return sorted;
  }

  @override
  void initState() {
    super.initState();
    _loadStorage();
  }

  Future<void> _loadStorage() async {
    try {
      final result = await _channel.invokeMapMethod<String, dynamic>('getStorageStats');
      if (!mounted || result == null) return;
      setState(() {
        _total = (result['totalBytes'] as num?)?.toInt() ?? 0;
        _free = (result['freeBytes'] as num?)?.toInt() ?? 0;
      });
    } on PlatformException {
      _notice('Storage information is unavailable on this device.');
    }
  }

  Future<void> _scanFiles() async {
    setState(() => _loading = true);
    try {
      final result = await FilePicker.platform.pickFiles(
        allowMultiple: true,
        withData: false,
        type: FileType.any,
      );
      if (result == null) return;
      final found = <PickedItem>[];
      for (final p in result.files) {
        final path = p.path;
        if (path == null) continue;
        try {
          final file = File(path);
          if (!await file.exists()) continue;
          final size = await file.length();
          final digest = await sha256.bind(file.openRead()).first;
          found.add(PickedItem(file, size, digest.toString()));
        } catch (_) {
          // Skip files that Android or the selected provider does not expose as a normal path.
        }
      }
      if (!mounted) return;
      setState(() {
        _items
          ..clear()
          ..addAll(found);
        _selected.clear();
        _scanned = true;
        _filter = 'All';
      });
      _notice('Scan complete: ${found.length} accessible file(s).');
    } catch (e) {
      _notice('Could not scan selected files. Try choosing ordinary local files.');
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _deleteSelected() async {
    final targets = _items.where((e) => _selected.contains(e.path)).toList();
    if (targets.isEmpty) {
      _notice('Select files first.');
      return;
    }
    final ok = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        backgroundColor: _panel,
        title: const Text('Delete selected files?'),
        content: Text('This will permanently delete ${targets.length} selected file(s), if Android permits it. Choose carefully.'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Cancel')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Delete')),
        ],
      ),
    );
    if (ok != true) return;
    var deleted = 0;
    for (final item in targets) {
      try {
        if (await item.file.exists()) {
          await item.file.delete();
          deleted++;
        }
      } catch (_) {}
    }
    if (!mounted) return;
    setState(() {
      _items.removeWhere((e) => _selected.contains(e.path));
      _selected.clear();
    });
    await _loadStorage();
    _notice('Deleted $deleted file(s). Some files may require approval in Android Files.');
  }

  Future<void> _openSystemStorage() async {
    try {
      await _channel.invokeMethod<void>('openStorageSettings');
    } on PlatformException {
      _notice('Please open Settings → Storage manually.');
    }
  }

  void _notice(String message) {
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(message)));
  }

  String _bytes(int bytes) {
    if (bytes <= 0) return '—';
    const units = ['B', 'KB', 'MB', 'GB', 'TB'];
    double value = bytes.toDouble();
    var index = 0;
    while (value >= 1024 && index < units.length - 1) {
      value /= 1024;
      index++;
    }
    return '${value.toStringAsFixed(index >= 3 ? 2 : 1)} ${units[index]}';
  }

  @override
  Widget build(BuildContext context) {
    final ratio = _total > 0 ? (_used / _total).clamp(0.0, 1.0) : 0.0;
    return Scaffold(
      appBar: AppBar(
        backgroundColor: _bg,
        title: const Row(children: [
          Icon(Icons.auto_awesome, color: _cyan),
          SizedBox(width: 10),
          Text('SADEK ', style: TextStyle(fontWeight: FontWeight.w900, letterSpacing: 1)),
          Text('CLEANER', style: TextStyle(color: _cyan, fontWeight: FontWeight.w900, letterSpacing: 1)),
        ]),
        actions: [IconButton(tooltip: 'Refresh storage', onPressed: _loadStorage, icon: const Icon(Icons.refresh))],
      ),
      body: SafeArea(
        child: ListView(
          padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
          children: [
            Container(
              padding: const EdgeInsets.all(20),
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(26),
                gradient: const LinearGradient(colors: [Color(0xFF1A2A40), Color(0xFF211A3C)], begin: Alignment.topLeft, end: Alignment.bottomRight),
                border: Border.all(color: _cyan.withOpacity(.22)),
              ),
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                const Text('YOUR STORAGE', style: TextStyle(color: _cyan, fontWeight: FontWeight.bold, letterSpacing: 2, fontSize: 12)),
                const SizedBox(height: 14),
                Text(_bytes(_free), style: const TextStyle(fontSize: 34, fontWeight: FontWeight.w900)),
                const Text('available space', style: TextStyle(color: Colors.white70)),
                const SizedBox(height: 20),
                ClipRRect(
                  borderRadius: BorderRadius.circular(20),
                  child: LinearProgressIndicator(value: ratio, minHeight: 9, backgroundColor: Colors.white12, color: _cyan),
                ),
                const SizedBox(height: 12),
                Row(children: [
                  Expanded(child: _stat('USED', _bytes(_used))),
                  Expanded(child: _stat('TOTAL', _bytes(_total))),
                  Expanded(child: _stat('FREE', _bytes(_free))),
                ]),
              ]),
            ),
            const SizedBox(height: 18),
            Row(children: [
              Expanded(child: _feature(Icons.manage_search, 'Scan Files', 'Choose files to analyze', _scanFiles)),
              const SizedBox(width: 12),
              Expanded(child: _feature(Icons.settings, 'System Cleaner', 'Open Android storage', _openSystemStorage)),
            ]),
            const SizedBox(height: 22),
            Row(children: [
              const Expanded(child: Text('FILE ANALYZER', style: TextStyle(fontWeight: FontWeight.w900, letterSpacing: 1.5))),
              if (_loading) const SizedBox(width: 18, height: 18, child: CircularProgressIndicator(strokeWidth: 2)),
            ]),
            const SizedBox(height: 10),
            Wrap(spacing: 8, children: [
              _filterChip('All'),
              _filterChip('Large'),
              _filterChip('Duplicates'),
            ]),
            const SizedBox(height: 10),
            if (!_scanned)
              _emptyPanel('No files scanned yet', 'Tap Scan Files and select files you want to analyze.')
            else if (_visibleItems.isEmpty)
              _emptyPanel('Nothing found in this view', 'Choose another filter or scan a different set of files.')
            else
              ..._visibleItems.map(_fileTile),
            if (_items.isNotEmpty) ...[
              const SizedBox(height: 14),
              SizedBox(
                width: double.infinity,
                child: FilledButton.icon(
                  onPressed: _deleteSelected,
                  icon: const Icon(Icons.delete_outline),
                  label: Text('Delete selected (${_selected.length})'),
                  style: FilledButton.styleFrom(backgroundColor: const Color(0xFFB83A58), padding: const EdgeInsets.symmetric(vertical: 15)),
                ),
              ),
            ],
            const SizedBox(height: 18),
            Container(
              padding: const EdgeInsets.all(14),
              decoration: BoxDecoration(color: _panel, borderRadius: BorderRadius.circular(16)),
              child: const Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Icon(Icons.shield_outlined, color: _cyan),
                SizedBox(width: 10),
                Expanded(child: Text('Privacy first: this app does not upload your files. Android may restrict access to protected folders. Deleting app data or another app’s cache is intentionally not automated.', style: TextStyle(color: Colors.white70, height: 1.4, fontSize: 12))),
              ]),
            ),
          ],
        ),
      ),
    );
  }

  Widget _stat(String title, String value) => Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
    Text(title, style: const TextStyle(fontSize: 10, color: Colors.white60, letterSpacing: 1.2)),
    const SizedBox(height: 4),
    Text(value, style: const TextStyle(fontSize: 13, fontWeight: FontWeight.bold)),
  ]);

  Widget _feature(IconData icon, String title, String subtitle, VoidCallback onTap) => InkWell(
    onTap: _loading ? null : onTap,
    borderRadius: BorderRadius.circular(20),
    child: Container(
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(color: _panel, borderRadius: BorderRadius.circular(20), border: Border.all(color: Colors.white10)),
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Icon(icon, color: _purple, size: 27),
        const SizedBox(height: 14),
        Text(title, style: const TextStyle(fontWeight: FontWeight.bold)),
        const SizedBox(height: 5),
        Text(subtitle, style: const TextStyle(fontSize: 11, color: Colors.white60)),
      ]),
    ),
  );

  Widget _filterChip(String label) => ChoiceChip(
    label: Text(label),
    selected: _filter == label,
    onSelected: (_) => setState(() => _filter = label),
    selectedColor: _cyan.withOpacity(.2),
    side: BorderSide(color: _filter == label ? _cyan : Colors.white12),
  );

  Widget _emptyPanel(String title, String subtitle) => Container(
    padding: const EdgeInsets.all(22),
    decoration: BoxDecoration(color: _panel, borderRadius: BorderRadius.circular(18)),
    child: Column(children: [
      const Icon(Icons.folder_open, size: 34, color: _cyan),
      const SizedBox(height: 10),
      Text(title, style: const TextStyle(fontWeight: FontWeight.bold)),
      const SizedBox(height: 5),
      Text(subtitle, textAlign: TextAlign.center, style: const TextStyle(color: Colors.white60, fontSize: 12)),
    ]),
  );

  Widget _fileTile(PickedItem item) {
    final selected = _selected.contains(item.path);
    return Container(
      margin: const EdgeInsets.only(bottom: 8),
      decoration: BoxDecoration(color: _panel, borderRadius: BorderRadius.circular(14)),
      child: CheckboxListTile(
        value: selected,
        onChanged: (v) => setState(() => v == true ? _selected.add(item.path) : _selected.remove(item.path)),
        activeColor: _cyan,
        title: Text(item.name, maxLines: 1, overflow: TextOverflow.ellipsis, style: const TextStyle(fontWeight: FontWeight.w600, fontSize: 13)),
        subtitle: Text('${_bytes(item.size)}  •  ${item.path}', maxLines: 2, overflow: TextOverflow.ellipsis, style: const TextStyle(color: Colors.white54, fontSize: 10)),
        secondary: Icon(item.size >= 50 * 1024 * 1024 ? Icons.video_file_outlined : Icons.insert_drive_file_outlined, color: _purple),
        controlAffinity: ListTileControlAffinity.leading,
      ),
    );
  }
}
