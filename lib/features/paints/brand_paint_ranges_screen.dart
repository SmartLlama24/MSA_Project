import 'package:flutter/material.dart';

import '../../app/app_theme.dart';
import '../../data/models.dart';
import 'brand_paints_screen.dart';
import 'paint_repository.dart';

class BrandPaintRangesScreen extends StatefulWidget {
  const BrandPaintRangesScreen({
    super.key,
    required this.brand,
    required this.repository,
  });

  final PaintBrand brand;
  final PaintRepository repository;

  @override
  State<BrandPaintRangesScreen> createState() => _BrandPaintRangesScreenState();
}

class _BrandPaintRangesScreenState extends State<BrandPaintRangesScreen> {
  List<PaintRange> _ranges = [];
  bool _isLoading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _loadRanges();
  }

  Future<void> _loadRanges() async {
    setState(() {
      _isLoading = true;
      _error = null;
    });
    try {
      final ranges = await widget.repository.getPaintRangesForBrand(
        widget.brand.id,
      );
      if (!mounted) return;
      setState(() {
        _ranges = ranges;
        _isLoading = false;
      });
    } catch (error) {
      if (!mounted) return;
      setState(() {
        _error = paintRepositoryErrorMessage(error);
        _isLoading = false;
      });
    }
  }

  void _openRange(PaintRange range) {
    Navigator.of(context).push(
      MaterialPageRoute<void>(
        builder: (_) => BrandPaintsScreen(
          brand: widget.brand,
          range: range,
          repository: widget.repository,
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: Text(widget.brand.name)),
      body: SafeArea(
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Padding(
              padding: const EdgeInsets.fromLTRB(20, 8, 20, 16),
              child: Text(
                'Paint ranges',
                style: Theme.of(context).textTheme.titleLarge,
              ),
            ),
            Expanded(child: _buildRanges()),
          ],
        ),
      ),
    );
  }

  Widget _buildRanges() {
    if (_isLoading) {
      return Center(
        child: CircularProgressIndicator(color: context.appPalette.accent),
      );
    }

    if (_error != null) {
      return Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Text(_error!, textAlign: TextAlign.center),
              const SizedBox(height: 12),
              TextButton.icon(
                onPressed: _loadRanges,
                icon: const Icon(Icons.refresh),
                label: const Text('Try again'),
              ),
            ],
          ),
        ),
      );
    }

    if (_ranges.isEmpty) {
      return Center(
        child: Padding(
          padding: const EdgeInsets.all(28),
          child: Text(
            'No paint ranges for ${widget.brand.name} yet.',
            textAlign: TextAlign.center,
            style: TextStyle(color: context.appPalette.mutedText),
          ),
        ),
      );
    }

    return RefreshIndicator(
      onRefresh: _loadRanges,
      color: context.appPalette.accent,
      child: GridView.builder(
        physics: const AlwaysScrollableScrollPhysics(),
        padding: const EdgeInsets.fromLTRB(20, 2, 20, 28),
        gridDelegate: const SliverGridDelegateWithMaxCrossAxisExtent(
          maxCrossAxisExtent: 260,
          mainAxisExtent: 198,
          crossAxisSpacing: 12,
          mainAxisSpacing: 12,
        ),
        itemCount: _ranges.length,
        itemBuilder: (context, index) {
          final range = _ranges[index];
          return _PaintRangeCard(range: range, onTap: () => _openRange(range));
        },
      ),
    );
  }
}

class _PaintRangeCard extends StatelessWidget {
  const _PaintRangeCard({required this.range, required this.onTap});

  final PaintRange range;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return Material(
      color: context.appPalette.surface,
      borderRadius: BorderRadius.circular(20),
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(20),
        child: Container(
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(20),
            border: Border.all(color: context.appPalette.border),
          ),
          clipBehavior: Clip.antiAlias,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Expanded(
                child: ColoredBox(
                  color: context.isDarkTheme
                      ? context.appPalette.elevatedSurface
                      : const Color(0xFF000000),
                ),
              ),
              Padding(
                padding: const EdgeInsets.symmetric(
                  horizontal: 14,
                  vertical: 13,
                ),
                child: Text(
                  range.name,
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                  style: Theme.of(context).textTheme.titleMedium,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
