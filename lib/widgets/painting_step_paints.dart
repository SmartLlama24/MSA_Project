import 'package:flutter/material.dart';

import '../app/app_theme.dart';
import '../data/models.dart';

String _paintSubtitle(CatalogPaint paint) {
  final brand = paint.brandName?.trim();
  final range = paint.rangeName?.trim();
  return [
    if (brand == null || brand.isEmpty) 'Unknown brand' else brand,
    if (range != null && range.isNotEmpty) range,
  ].join(' · ');
}

class PaintingStepPaints extends StatelessWidget {
  const PaintingStepPaints({
    super.key,
    required this.paints,
    required this.onEdit,
    required this.onTapPaint,
  });

  final List<CatalogPaint> paints;
  final VoidCallback onEdit;
  final ValueChanged<CatalogPaint> onTapPaint;

  @override
  Widget build(BuildContext context) => Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [
      Row(
        children: [
          Expanded(
            child: Text(
              paints.isEmpty ? 'No paints associated' : 'Paints',
              style: TextStyle(
                color: context.appPalette.mutedText,
                fontWeight: FontWeight.w600,
              ),
            ),
          ),
          TextButton.icon(
            onPressed: onEdit,
            style: TextButton.styleFrom(
              visualDensity: VisualDensity.compact,
              padding: const EdgeInsets.symmetric(horizontal: 8),
              tapTargetSize: MaterialTapTargetSize.shrinkWrap,
            ),
            icon: Icon(
              paints.isEmpty ? Icons.add : Icons.palette_outlined,
              size: 18,
            ),
            label: Text(paints.isEmpty ? 'Add paints' : 'Edit paints'),
          ),
        ],
      ),
      for (final paint in paints)
        ListTile(
          dense: true,
          contentPadding: EdgeInsets.zero,
          onTap: () => onTapPaint(paint),
          leading: _PaintSwatch(paint: paint),
          title: Text(paint.name),
          subtitle: Text(_paintSubtitle(paint)),
          trailing: Tooltip(
            message: _statusLabel(paint.userStatus),
            child: Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                Text(
                  _statusLabel(paint.userStatus),
                  style: TextStyle(
                    color: _statusColor(context, paint.userStatus),
                    fontSize: 12,
                    fontWeight: FontWeight.w600,
                  ),
                ),
                const SizedBox(width: 6),
                Icon(
                  _statusIcon(context, paint.userStatus),
                  color: _statusColor(context, paint.userStatus),
                  size: 20,
                ),
              ],
            ),
          ),
        ),
    ],
  );
}

String _statusLabel(PaintOwnershipStatus status) => switch (status) {
  PaintOwnershipStatus.owned => 'Owned',
  PaintOwnershipStatus.wanted => 'Wanted',
  PaintOwnershipStatus.unowned => 'Unowned',
};

IconData _statusIcon(BuildContext context, PaintOwnershipStatus status) =>
    switch (status) {
      PaintOwnershipStatus.owned => Icons.check_circle_outline,
      PaintOwnershipStatus.wanted => Icons.bookmark,
      PaintOwnershipStatus.unowned => context.isDarkTheme
          ? Icons.radio_button_unchecked
          : Icons.error_outline,
    };

Color _statusColor(BuildContext context, PaintOwnershipStatus status) {
  if (!context.isDarkTheme) {
    return switch (status) {
      PaintOwnershipStatus.owned => const Color(0xFF70C98B),
      PaintOwnershipStatus.wanted => const Color(0xFFE2B85C),
      PaintOwnershipStatus.unowned => const Color(0xFFE07171),
    };
  }
  return switch (status) {
    PaintOwnershipStatus.owned => context.appPalette.success,
    PaintOwnershipStatus.wanted => context.appPalette.secondaryAccent,
    PaintOwnershipStatus.unowned => context.appPalette.mutedText,
  };
}

class _PaintSwatch extends StatelessWidget {
  const _PaintSwatch({required this.paint});

  final CatalogPaint paint;

  @override
  Widget build(BuildContext context) => Container(
    width: 30,
    height: 30,
    decoration: BoxDecoration(
      color: paint.color ?? context.appPalette.elevatedSurface,
      shape: BoxShape.circle,
      border: Border.all(color: context.appPalette.border),
    ),
    child: paint.color == null
        ? const Icon(Icons.palette_outlined, size: 16)
        : null,
  );
}
