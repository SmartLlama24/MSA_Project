import 'package:flutter/material.dart';

import '../../app/app_theme.dart';
import '../../data/models.dart';
import '../paints/paint_color_sorting.dart';
import '../paints/paint_repository.dart';
import 'project_repository.dart';

class StepPaintPickerDialog extends StatefulWidget {
  const StepPaintPickerDialog({
    super.key,
    required this.stepTitle,
    required this.selectedPaints,
    required this.paintRepository,
    required this.onSave,
  });

  final String stepTitle;
  final List<CatalogPaint> selectedPaints;
  final PaintRepository paintRepository;
  final Future<void> Function(List<CatalogPaint> paints) onSave;

  @override
  State<StepPaintPickerDialog> createState() => _StepPaintPickerDialogState();
}

class _StepPaintPickerDialogState extends State<StepPaintPickerDialog> {
  final _searchController = TextEditingController();
  late final Set<String> _selectedIds;
  List<CatalogPaint> _paints = [];
  List<PaintBrand> _brands = [];
  final Map<String, List<PaintRange>> _rangesByBrand = {};
  bool _isLoading = true;
  bool _isSaving = false;
  String _query = '';
  String? _selectedBrandId;
  String? _selectedRangeId;
  String? _loadingRangesForBrandId;
  String? _rangeError;
  String? _error;

  @override
  void initState() {
    super.initState();
    _selectedIds = widget.selectedPaints.map((paint) => paint.id).toSet();
    _loadPaints();
  }

  @override
  void dispose() {
    _searchController.dispose();
    super.dispose();
  }

  Future<void> _loadPaints() async {
    setState(() {
      _isLoading = true;
      _error = null;
    });
    try {
      final brands = await widget.paintRepository.getBrands();
      final paints = await widget.paintRepository.getCatalogPaints();
      if (!mounted) return;
      setState(() {
        _brands = brands;
        _paints = paints;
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

  Future<void> _loadRanges(String brandId) async {
    setState(() {
      _loadingRangesForBrandId = brandId;
      _rangeError = null;
    });
    try {
      final ranges = await widget.paintRepository.getPaintRangesForBrand(
        brandId,
      );
      if (!mounted) return;
      setState(() {
        _rangesByBrand[brandId] = ranges;
        if (_loadingRangesForBrandId == brandId) {
          _loadingRangesForBrandId = null;
        }
      });
    } catch (error) {
      if (!mounted) return;
      setState(() {
        if (_selectedBrandId == brandId) {
          _rangeError = paintRepositoryErrorMessage(error);
        }
        if (_loadingRangesForBrandId == brandId) {
          _loadingRangesForBrandId = null;
        }
      });
    }
  }

  void _selectBrand(String? brandId) {
    if (_selectedBrandId == brandId) return;
    final rangesAreCached =
        brandId != null && _rangesByBrand.containsKey(brandId);
    setState(() {
      _selectedBrandId = brandId;
      _selectedRangeId = null;
      _rangeError = null;
      _loadingRangesForBrandId = rangesAreCached ? null : brandId;
    });
    if (brandId != null && !rangesAreCached) {
      _loadRanges(brandId);
    }
  }

  void _resetFilters() {
    _searchController.clear();
    setState(() {
      _query = '';
      _selectedBrandId = null;
      _selectedRangeId = null;
      _loadingRangesForBrandId = null;
      _rangeError = null;
    });
  }

  Future<void> _save() async {
    setState(() {
      _isSaving = true;
      _error = null;
    });
    try {
      await widget.onSave(
        _paints.where((paint) => _selectedIds.contains(paint.id)).toList(),
      );
      if (mounted) Navigator.of(context).pop(true);
    } catch (error) {
      if (!mounted) return;
      setState(() {
        _error = projectDetailsErrorMessage(error);
        _isSaving = false;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final query = _query.trim().toLowerCase();
    final filteredPaints = _paints.where((paint) {
      final matchesBrand =
          _selectedBrandId == null || paint.brandId == _selectedBrandId;
      final matchesRange =
          _selectedRangeId == null || paint.rangeId == _selectedRangeId;
      final matchesSearch =
          query.isEmpty ||
          paint.name.toLowerCase().contains(query) ||
          (paint.brandName?.toLowerCase().contains(query) ?? false) ||
          (paint.rangeName?.toLowerCase().contains(query) ?? false);
      return matchesBrand && matchesRange && matchesSearch;
    }).toList()..sort(_comparePaints);

    return AlertDialog(
      title: Text('Paints for ${widget.stepTitle}'),
      content: SizedBox(
        width: 440,
        height: MediaQuery.sizeOf(context).height * 0.55,
        child: Column(
          children: [
            TextField(
              controller: _searchController,
              onChanged: (value) => setState(() => _query = value),
              decoration: InputDecoration(
                hintText: 'Search paints, brands, or ranges',
                prefixIcon: const Icon(Icons.search),
                suffixIcon: _query.isEmpty
                    ? null
                    : IconButton(
                        tooltip: 'Clear search',
                        onPressed: () {
                          _searchController.clear();
                          setState(() => _query = '');
                        },
                        icon: const Icon(Icons.close),
                      ),
                filled: true,
                fillColor: context.appPalette.surface,
                border: OutlineInputBorder(
                  borderRadius: BorderRadius.circular(14),
                  borderSide: BorderSide.none,
                ),
              ),
            ),
            const SizedBox(height: 8),
            _buildBrandFilters(),
            if (_selectedBrandId != null) ...[
              const SizedBox(height: 4),
              _buildRangeFilters(),
            ],
            const SizedBox(height: 12),
            Expanded(child: _buildPaintList(filteredPaints)),
          ],
        ),
      ),
      actions: [
        TextButton(
          onPressed: _isSaving ? null : () => Navigator.pop(context),
          child: const Text('Cancel'),
        ),
        FilledButton(
          onPressed: _isSaving || _isLoading || _error != null ? null : _save,
          style: FilledButton.styleFrom(
            backgroundColor: context.appPalette.accent,
            foregroundColor: context.appPalette.onAccent,
          ),
          child: _isSaving
              ? SizedBox(
                  width: 18,
                  height: 18,
                  child: CircularProgressIndicator(
                    strokeWidth: 2,
                    color: context.appPalette.onAccent,
                  ),
                )
              : const Text('Save paints'),
        ),
      ],
    );
  }

  int _comparePaints(CatalogPaint first, CatalogPaint second) {
    final colorComparison = comparePaintColors(first, second);
    if (colorComparison != 0) return colorComparison;
    final brandComparison = (first.brandName ?? '').compareTo(
      second.brandName ?? '',
    );
    if (brandComparison != 0) return brandComparison;
    final rangeComparison = (first.rangeName ?? '').compareTo(
      second.rangeName ?? '',
    );
    if (rangeComparison != 0) return rangeComparison;
    return first.id.compareTo(second.id);
  }

  Widget _buildBrandFilters() {
    final hasFilters =
        _selectedBrandId != null ||
        _selectedRangeId != null ||
        _query.isNotEmpty;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          children: [
            Text('Brand', style: Theme.of(context).textTheme.labelLarge),
            const Spacer(),
            if (hasFilters)
              TextButton(
                onPressed: _resetFilters,
                child: const Text('Clear filters'),
              ),
          ],
        ),
        _choiceChipRow([
          _filterChip(
            label: 'All brands',
            selected: _selectedBrandId == null,
            onSelected: () => _selectBrand(null),
          ),
          for (final brand in _brands)
            _filterChip(
              label: brand.name,
              selected: _selectedBrandId == brand.id,
              onSelected: () => _selectBrand(brand.id),
            ),
        ]),
      ],
    );
  }

  Widget _buildRangeFilters() {
    final brandId = _selectedBrandId!;
    final ranges = _rangesByBrand[brandId] ?? const <PaintRange>[];
    final isLoading = _loadingRangesForBrandId == brandId;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          children: [
            Text('Range', style: Theme.of(context).textTheme.labelLarge),
            if (isLoading) ...[
              const SizedBox(width: 8),
              SizedBox(
                width: 14,
                height: 14,
                child: CircularProgressIndicator(
                  strokeWidth: 2,
                  color: context.appPalette.accent,
                ),
              ),
            ],
          ],
        ),
        _choiceChipRow([
          _filterChip(
            label: 'All ranges',
            selected: _selectedRangeId == null,
            onSelected: () => setState(() => _selectedRangeId = null),
          ),
          for (final range in ranges)
            _filterChip(
              label: range.name,
              selected: _selectedRangeId == range.id,
              onSelected: () => setState(() => _selectedRangeId = range.id),
            ),
        ]),
        if (_rangeError != null)
          Row(
            children: [
              Expanded(
                child: Text(
                  _rangeError!,
                  style: TextStyle(color: Theme.of(context).colorScheme.error),
                ),
              ),
              TextButton(
                onPressed: () => _loadRanges(brandId),
                child: const Text('Retry'),
              ),
            ],
          ),
      ],
    );
  }

  Widget _choiceChipRow(List<Widget> chips) => SingleChildScrollView(
    scrollDirection: Axis.horizontal,
    child: Row(
      children: [
        for (var index = 0; index < chips.length; index++) ...[
          if (index > 0) const SizedBox(width: 6),
          chips[index],
        ],
      ],
    ),
  );

  Widget _filterChip({
    required String label,
    required bool selected,
    required VoidCallback onSelected,
  }) => ChoiceChip(
    label: Text(label),
    selected: selected,
    onSelected: (_) => onSelected(),
    selectedColor: context.appPalette.accent,
    backgroundColor: context.appPalette.surface,
    labelStyle: TextStyle(
      color: selected
          ? context.appPalette.onAccent
          : context.appPalette.mutedText,
      fontWeight: FontWeight.w600,
    ),
    side: BorderSide.none,
    showCheckmark: false,
  );

  Widget _buildPaintList(List<CatalogPaint> paints) {
    if (_isLoading) {
      return Center(
        child: CircularProgressIndicator(color: context.appPalette.accent),
      );
    }
    if (_error != null) {
      return Center(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Text(_error!, textAlign: TextAlign.center),
            const SizedBox(height: 8),
            TextButton.icon(
              onPressed: _loadPaints,
              icon: const Icon(Icons.refresh),
              label: const Text('Try again'),
            ),
          ],
        ),
      );
    }
    if (_paints.isEmpty) {
      return const Center(child: Text('The paint catalog is empty.'));
    }
    if (paints.isEmpty) {
      return const Center(child: Text('No paints match your search.'));
    }
    return ListView.builder(
      itemCount: paints.length,
      itemBuilder: (context, index) {
        final paint = paints[index];
        final color = paint.color;
        final details = [
          if (paint.brandName != null) paint.brandName!,
          if (paint.rangeName != null) paint.rangeName!,
        ].join(' · ');
        return CheckboxListTile(
          key: ValueKey(paint.id),
          value: _selectedIds.contains(paint.id),
          onChanged: _isSaving
              ? null
              : (selected) {
                  setState(() {
                    if (selected == true) {
                      _selectedIds.add(paint.id);
                    } else {
                      _selectedIds.remove(paint.id);
                    }
                  });
                },
          controlAffinity: ListTileControlAffinity.leading,
          title: Text(paint.name),
          subtitle: Text(details.isEmpty ? 'Unknown brand' : details),
          secondary: color == null
              ? null
              : Container(
                  width: 22,
                  height: 22,
                  decoration: BoxDecoration(
                    color: color,
                    shape: BoxShape.circle,
                    border: Border.all(color: context.appPalette.border),
                  ),
                ),
        );
      },
    );
  }
}
