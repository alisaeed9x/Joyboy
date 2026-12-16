import 'dart:typed_data';
import 'package:flutter/services.dart';
import 'package:flutter/widgets.dart';
import 'motion.dart';

const channel = MethodChannel('joy/history');

void main() => runApp(const JoyApp());

class Pal {
  Pal(Map? m)
      : bg = _c(m, 'bg', 0xFF000000),
        surface = _c(m, 'surface', 0xFF161616),
        text = _c(m, 'text', 0xFFFFFFFF),
        muted = _c(m, 'muted', 0xFF9A9A9A),
        primary = _c(m, 'primary', 0xFFE6D8C5),
        onPrimary = _c(m, 'onPrimary', 0xFF0F0F0F),
        danger = _c(m, 'danger', 0xFFE5484D);
  final Color bg, surface, text, muted, primary, onPrimary, danger;
  static Color _c(Map? m, String k, int d) => Color(((m?[k] as int?) ?? d) & 0xFFFFFFFF);
}

class JoyApp extends StatelessWidget {
  const JoyApp({super.key});
  @override
  Widget build(BuildContext context) => WidgetsApp(
        color: const Color(0xFF000000),
        debugShowCheckedModeBanner: false,
        builder: (_, child) => Directionality(textDirection: TextDirection.rtl, child: child!),
        onGenerateRoute: (s) => PageRouteBuilder(settings: s, pageBuilder: (_, __, ___) => const HistoryPage()),
      );
}

class HistoryPage extends StatefulWidget {
  const HistoryPage({super.key});
  @override
  State<HistoryPage> createState() => _HistoryPageState();
}

class _HistoryPageState extends State<HistoryPage> {
  Map data = {};
  Pal p = Pal(null);
  int tab = 0;
  int gen = 0;
  int sheets = 0;

  @override
  void initState() {
    super.initState();
    channel.setMethodCallHandler((call) async {
      if (call.method == 'reload') {
        final page = call.arguments as int?;
        if (page != null) tab = page;
        await load();
      }
    });
    load();
  }

  Future<void> load() async {
    final m = await channel.invokeMethod<Map>('load');
    if (!mounted || m == null) return;
    setState(() {
      data = m;
      p = Pal(m['colors'] as Map?);
      final page = m['page'] as int?;
      if (gen == 0 && page != null) tab = page;
      gen++;
    });
  }

  Future<void> act(String method, [Map? args]) async {
    await channel.invokeMethod(method, args);
    await load();
  }

  List<Map> list(String k) => ((data[k] as List?) ?? const []).cast<Map>();

  TextStyle st(double size, Color c, [bool bold = false]) =>
      TextStyle(fontSize: size, color: c, fontWeight: bold ? FontWeight.w700 : FontWeight.w400);

  Widget button(String label, VoidCallback onTap, {bool on = false}) => Press(
        onTap: onTap,
        child: AnimatedContainer(
          duration: JoyMotion.shut,
          curve: JoyMotion.close,
          margin: const EdgeInsets.symmetric(horizontal: 3),
          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
          decoration: BoxDecoration(color: on ? p.primary : p.surface, borderRadius: BorderRadius.circular(16)),
          child: Text(label, style: st(13, on ? p.onPrimary : p.text, true)),
        ),
      );

  Future<void> sheet(String title, List<(String, VoidCallback)> items) async {
    sheets++;
    channel.invokeMethod('sheet', {'open': true});
    await showGeneralDialog(
      context: context,
      barrierDismissible: true,
      barrierLabel: 'close',
      barrierColor: const Color(0x99000000),
      transitionDuration: JoyMotion.open,
      transitionBuilder: (_, a, __, child) => SlideTransition(
        position: Tween(begin: const Offset(0, 1), end: Offset.zero)
            .animate(CurvedAnimation(parent: a, curve: JoyMotion.bounce, reverseCurve: JoyMotion.close.flipped)),
        child: child,
      ),
      pageBuilder: (ctx, _, __) => Directionality(
        textDirection: TextDirection.rtl,
        child: Align(
          alignment: Alignment.bottomCenter,
          child: Container(
            width: double.infinity,
            padding: EdgeInsets.fromLTRB(16, 16, 16, 24 + MediaQuery.of(ctx).padding.bottom),
            decoration: BoxDecoration(color: p.surface, borderRadius: const BorderRadius.vertical(top: Radius.circular(28))),
            child: DefaultTextStyle(
              style: st(15, p.text),
              child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                Text(title, maxLines: 2, overflow: TextOverflow.ellipsis, style: st(13, p.muted)),
                for (final (label, go) in items)
                  Press(
                    onTap: () {
                      Navigator.of(ctx).pop();
                      go();
                    },
                    child: Padding(padding: const EdgeInsets.symmetric(vertical: 13), child: Text(label, style: st(15, p.text, true))),
                  ),
              ]),
            ),
          ),
        ),
      ),
    );
    sheets--;
    channel.invokeMethod('sheet', {'open': sheets > 0});
  }

  Widget card(Map m, int i) {
    final dl = tab == 1;
    final ok = m['ok'] != false;
    final pct = (m['pct'] as int?) ?? -1;
    final title = (m['title'] as String?) ?? '';
    final id = m['id'] as String;
    void open() => act(dl ? 'openDl' : 'open', {'id': id});
    void menu() => sheet(title, [
          if (ok) ('▶ فتح', open),
          if (dl && ok) ('📤 مشاركة', () => act('share', {'id': id})),
          if (dl && !ok) ('🔁 إعادة المحاولة', () => act('retry', {'id': id})),
          ('🗑 شيله من السجل', () => act(dl ? 'removeDl' : 'remove', {'id': id})),
          if (dl && ok)
            ('❌ مسح الملف من الجهاز كمان', () => sheet('هيتمسح «$title» من الجهاز نهائيًا', [('مسح', () => act('deleteFile', {'id': id})), ('إلغاء', () {})])),
        ]);
    return SizedBox(
      width: 150,
      child: Press(
        onTap: open,
        onLongPress: menu,
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Container(
            height: 84,
            width: 150,
            clipBehavior: Clip.antiAlias,
            decoration: BoxDecoration(color: p.surface, borderRadius: BorderRadius.circular(12)),
            foregroundDecoration: ok ? null : BoxDecoration(border: Border.all(color: p.danger), borderRadius: BorderRadius.circular(12)),
            child: Stack(fit: StackFit.expand, children: [
              Center(child: Text((m['emoji'] as String?) ?? '🎬', style: st(26, p.muted))),
              Thumb(key: ValueKey('$tab:$id'), item: m, dl: dl),
              if (pct >= 0)
                Align(
                  alignment: Alignment.bottomLeft,
                  child: FractionallySizedBox(widthFactor: pct.clamp(0, 100) / 100, child: Container(height: 3, color: p.primary)),
                ),
            ]),
          ),
          const SizedBox(height: 4),
          Text(title, maxLines: 2, overflow: TextOverflow.ellipsis, style: st(11.5, p.text)),
          Text((m['meta'] as String?) ?? '', maxLines: 1, overflow: TextOverflow.ellipsis, style: st(10, ok ? p.muted : p.danger)),
        ]),
      ),
    );
  }

  Widget rail(String label, List<Map> items, String empty, int order) => ItemIn(
        key: ValueKey('$tab:$label'),
        index: order,
        child: Padding(
          padding: const EdgeInsets.symmetric(vertical: 8),
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(items.isEmpty ? label : '$label  (${items.length})', style: st(15, p.text, true)),
            const SizedBox(height: 6),
            if (items.isEmpty)
              Text(empty, style: st(12, p.muted))
            else
              SizedBox(
                height: 146,
                child: ListView.separated(
                  scrollDirection: Axis.horizontal,
                  itemCount: items.length,
                  separatorBuilder: (_, __) => const SizedBox(width: 8),
                  itemBuilder: (_, i) => card(items[i], i),
                ),
              ),
          ]),
        ),
      );

  List<Widget> rails() {
    if (tab == 0) {
      final all = list('watch');
      List<Map> g(String k) => all.where((e) => e['group'] == k).take(60).toList();
      return [
        rail('🕘 الكل', all.take(60).toList(), 'لسه مفيش حاجة اتشافت', 0),
        rail('📂 ميديا', g('media'), 'مفيش ميديا اتشغّلت', 1),
        rail('▶ يوتيوب', g('yt'), 'مفيش يوتيوب اتشاف', 2),
        rail('🌐 المتصفح', g('web'), 'مفيش فيديوهات من المتصفح', 3),
      ];
    }
    final all = list('dl');
    List<Map> g(String k) => all.where((e) => e['ok'] != false && e['group'] == k).take(60).toList();
    final bad = all.where((e) => e['ok'] == false).take(60).toList();
    return [
      rail('⬇ الكل', all.take(60).toList(), 'لسه مفيش تحميلات اتسجّلت', 0),
      rail('🎬 فيديو', g('vid'), 'مفيش فيديوهات متحمّلة', 1),
      rail('🎧 صوت', g('aud'), 'مفيش صوتيات متحمّلة', 2),
      rail('📦 ملفات', g('file'), 'مفيش ملفات تانية', 3),
      if (bad.isNotEmpty) rail('⏸ واقفة / فشلت', bad, '', 4),
    ];
  }

  @override
  Widget build(BuildContext context) {
    final pad = MediaQuery.of(context).padding;
    return ColoredBox(
      color: p.bg,
      child: DefaultTextStyle(
        style: st(14, p.text),
        child: Column(children: [
          Padding(
            padding: EdgeInsets.fromLTRB(10, pad.top + 12, 14, 6),
            child: Row(children: [
              Expanded(child: Text('🕘 السجل', style: st(19, p.text, true))),
              button('🗑 مسح', () => sheet(tab == 0 ? 'هيتمسح سجل المشاهدة كله (مش بيمس الملفات)' : 'هيتمسح سجل التحميلات بس، الملفات هتفضل', [
                    ('مسح', () => act('clear', {'page': tab})),
                    ('إلغاء', () {}),
                  ])),
              button('✕', () => channel.invokeMethod('close')),
            ]),
          ),
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
            child: Row(children: [
              button('🎬 المشاهدة', () => setState(() => tab = 0), on: tab == 0),
              button('⬇ التحميلات', () => setState(() => tab = 1), on: tab == 1),
            ]),
          ),
          Expanded(
            child: AnimatedSwitcher(
              duration: JoyMotion.open,
              reverseDuration: const Duration(milliseconds: 180),
              transitionBuilder: (child, a) => FadeTransition(
                opacity: a,
                child: ScaleTransition(scale: Tween(begin: 0.93, end: 1.0).animate(CurvedAnimation(parent: a, curve: JoyMotion.bounce)), child: child),
              ),
              child: ListView(
                key: ValueKey(tab),
                padding: const EdgeInsets.fromLTRB(12, 4, 12, 110),
                physics: const BouncingScrollPhysics(),
                children: rails(),
              ),
            ),
          ),
        ]),
      ),
    );
  }
}

class Thumb extends StatefulWidget {
  const Thumb({super.key, required this.item, required this.dl});
  final Map item;
  final bool dl;
  @override
  State<Thumb> createState() => _ThumbState();
}

class _ThumbState extends State<Thumb> {
  Uint8List? bytes;

  @override
  void initState() {
    super.initState();
    if (widget.item['yt'] == null && widget.item['thumb'] == true) fetch();
  }

  Future<void> fetch() async {
    final b = await channel.invokeMethod<Uint8List>('thumb', {'id': widget.item['id'], 'dl': widget.dl});
    if (mounted && b != null) setState(() => bytes = b);
  }

  @override
  Widget build(BuildContext context) {
    final yt = widget.item['yt'] as String?;
    if (yt != null) {
      return Image.network(yt, fit: BoxFit.cover, errorBuilder: (_, __, ___) => const SizedBox.shrink());
    }
    final b = bytes;
    return b == null ? const SizedBox.shrink() : Image.memory(b, fit: BoxFit.cover, cacheWidth: 400, gaplessPlayback: true);
  }
}
