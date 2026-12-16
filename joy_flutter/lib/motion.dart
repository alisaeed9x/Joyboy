import 'package:flutter/widgets.dart';

/// لغة الحركة الموحّدة (نفس أرقام Motion.kt)
class JoyMotion {
  static const bounce = Cubic(0.35, 0, 0.15, 1.12);
  static const close = Cubic(0.4, 0, 0.2, 1);
  static const open = Duration(milliseconds: 480);
  static const shut = Duration(milliseconds: 380);
  static const item = Duration(milliseconds: 380);
  static const stagger = 38;
}

/// دخول بند: صعود 20 + تكبير من 0.92 بارتداد
class ItemIn extends StatefulWidget {
  const ItemIn({super.key, required this.index, required this.child});
  final int index;
  final Widget child;
  @override
  State<ItemIn> createState() => _ItemInState();
}

class _ItemInState extends State<ItemIn> with SingleTickerProviderStateMixin {
  late final AnimationController c = AnimationController(vsync: this, duration: JoyMotion.item);

  @override
  void initState() {
    super.initState();
    final wait = widget.index < 8 ? widget.index * JoyMotion.stagger : 0;
    Future.delayed(Duration(milliseconds: wait), () {
      if (mounted) c.forward();
    });
  }

  @override
  void dispose() {
    c.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => AnimatedBuilder(
        animation: c,
        child: widget.child,
        builder: (_, child) {
          final t = JoyMotion.bounce.transform(c.value);
          return Opacity(
            opacity: c.value,
            child: Transform.translate(
              offset: Offset(0, 20 * (1 - t)),
              child: Transform.scale(scale: 0.92 + 0.08 * t, child: child),
            ),
          );
        },
      );
}

/// ضغطة: تصغير 0.94 ورجوع بارتداد
class Press extends StatefulWidget {
  const Press({super.key, required this.onTap, this.onLongPress, required this.child});
  final VoidCallback onTap;
  final VoidCallback? onLongPress;
  final Widget child;
  @override
  State<Press> createState() => _PressState();
}

class _PressState extends State<Press> {
  bool down = false;
  void set(bool v) => setState(() => down = v);

  @override
  Widget build(BuildContext context) => GestureDetector(
        behavior: HitTestBehavior.opaque,
        onTapDown: (_) => set(true),
        onTapUp: (_) => set(false),
        onTapCancel: () => set(false),
        onTap: widget.onTap,
        onLongPress: widget.onLongPress == null
            ? null
            : () {
                set(false);
                widget.onLongPress!();
              },
        child: AnimatedScale(
          scale: down ? 0.94 : 1,
          duration: const Duration(milliseconds: 260),
          curve: JoyMotion.bounce,
          child: widget.child,
        ),
      );
}
