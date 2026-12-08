import 'package:flutter/material.dart';

enum ProjectStatus { inProgress, planned, completed }

class PaintingProject {
  const PaintingProject({
    this.id,
    required this.name,
    required this.subject,
    required this.progress,
    required this.status,
    required this.icon,
    required this.colors,
    this.completedStepCount = 0,
    this.totalStepCount = 0,
    this.coverPhotoId,
    this.coverPhotoUrl,
    this.lastStepCompletedAt,
    this.sourceSchemeId,
  });

  final String? id;
  final String name;
  final String subject;
  final double progress;
  final ProjectStatus status;
  final IconData icon;
  final List<Color> colors;
  final int completedStepCount;
  final int totalStepCount;
  final String? coverPhotoId;
  final String? coverPhotoUrl;
  final DateTime? lastStepCompletedAt;
  final String? sourceSchemeId;

  String? get coverImagePath =>
      coverPhotoUrl ??
      (id != null && coverPhotoId != null ? '/api/projects/$id/cover' : null);

  factory PaintingProject.fromMap(Map<String, dynamic> map) {
    final projectId = map['id'] as String?;
    final coverPhotoId =
        map['coverPhotoId'] as String? ?? map['cover_photo_id'] as String?;
    final coverPhotoUrl = map['coverPhotoUrl'] as String? ??
        map['cover_photo_url'] as String? ??
        (projectId != null && coverPhotoId != null
            ? '/api/projects/$projectId/cover'
            : null);
    final storedStatus = switch (map['status']) {
      'in_progress' => ProjectStatus.inProgress,
      'completed' => ProjectStatus.completed,
      _ => ProjectStatus.planned,
    };
    final progressValue = map['progress'];
    final progress = progressValue is num
        ? progressValue.toDouble().clamp(0.0, 1.0)
        : 0.0;
    final stepRows = map['project_steps'];
    final stepMaps = stepRows is List
        ? stepRows.whereType<Map<String, dynamic>>().toList()
        : <Map<String, dynamic>>[];
    final completedCountValue =
        map['completedStepCount'] ?? map['completed_step_count'];
    final totalCountValue = map['totalStepCount'] ?? map['total_step_count'];
    final completedStepCount = completedCountValue is num
        ? completedCountValue.toInt()
        : stepMaps
              .where(
                (step) =>
                    step['isCompleted'] == true || step['is_completed'] == true,
              )
              .length;
    final totalStepCount = totalCountValue is num
        ? totalCountValue.toInt()
        : stepMaps.length;
    final lastCompletionValue =
        map['lastStepCompletedAt'] ?? map['last_step_completed_at'];
    final lastStepCompletedAt = lastCompletionValue is DateTime
        ? lastCompletionValue
        : lastCompletionValue is String
        ? DateTime.tryParse(lastCompletionValue)
        : null;
    final status = stepRows is! List || storedStatus == ProjectStatus.completed
        ? storedStatus
        : completedStepCount == 0
        ? ProjectStatus.planned
        : ProjectStatus.inProgress;
    return PaintingProject(
      id: projectId,
      name: map['name'] as String? ?? 'Untitled project',
      subject: map['subject'] as String? ?? '',
      progress: progress,
      status: status,
      icon: _projectIcon(status),
      colors: _projectColors(status),
      completedStepCount: completedStepCount,
      totalStepCount: totalStepCount,
      coverPhotoId: coverPhotoId,
      coverPhotoUrl: coverPhotoUrl,
      lastStepCompletedAt: lastStepCompletedAt,
      sourceSchemeId: map['sourceSchemeId'] as String? ??
          map['source_scheme_id'] as String?,
    );
  }

  PaintingProject copyWith({
    ProjectStatus? status,
    int? completedStepCount,
    int? totalStepCount,
    String? coverPhotoId,
    String? coverPhotoUrl,
    DateTime? lastStepCompletedAt,
    String? sourceSchemeId,
    bool clearCover = false,
  }) => PaintingProject(
    id: id,
    name: name,
    subject: subject,
    progress: progress,
    status: status ?? this.status,
    icon: icon,
    colors: colors,
    completedStepCount: completedStepCount ?? this.completedStepCount,
    totalStepCount: totalStepCount ?? this.totalStepCount,
    coverPhotoId: clearCover ? null : coverPhotoId ?? this.coverPhotoId,
    coverPhotoUrl: clearCover ? null : coverPhotoUrl ?? this.coverPhotoUrl,
    lastStepCompletedAt: lastStepCompletedAt ?? this.lastStepCompletedAt,
    sourceSchemeId: sourceSchemeId ?? this.sourceSchemeId,
  );

  Map<String, dynamic> toCreateMap() => {
    'name': name,
    'subject': subject,
    if (sourceSchemeId != null) 'sourceSchemeId': sourceSchemeId,
  };

  Map<String, dynamic> toUpdateMap() => {
    'name': name,
    'subject': subject,
    'status': _statusToDatabase(status),
    'progress': progress,
  };

  static String _statusToDatabase(ProjectStatus status) => switch (status) {
    ProjectStatus.planned => 'planned',
    ProjectStatus.inProgress => 'in_progress',
    ProjectStatus.completed => 'completed',
  };

  static IconData _projectIcon(ProjectStatus status) => switch (status) {
    ProjectStatus.planned => Icons.nightlight_outlined,
    ProjectStatus.inProgress => Icons.shield_outlined,
    ProjectStatus.completed => Icons.whatshot_outlined,
  };

  static List<Color> _projectColors(ProjectStatus status) => switch (status) {
    ProjectStatus.planned => const [Color(0xFF6D687D), Color(0xFF302D3D)],
    ProjectStatus.inProgress => const [Color(0xFF40536B), Color(0xFF202A38)],
    ProjectStatus.completed => const [Color(0xFF9B7041), Color(0xFF493324)],
  };
}

class ProjectPhoto {
  const ProjectPhoto({
    required this.id,
    required this.projectId,
    required this.createdAt,
    this.projectStepId,
    this.imageType = 'reference',
    this.originalFilename,
    this.contentType,
    this.fileSize,
    this.imageUrl,
  });

  final String id;
  final String projectId;
  final DateTime createdAt;
  final String? projectStepId;
  final String imageType;
  final String? originalFilename;
  final String? contentType;
  final int? fileSize;
  final String? imageUrl;

  factory ProjectPhoto.fromMap(Map<String, dynamic> map) => ProjectPhoto(
    id: map['id'] as String,
    projectId: (map['projectId'] ?? map['project_id']) as String,
    createdAt: DateTime.parse((map['createdAt'] ?? map['created_at']) as String),
    projectStepId: (map['projectStepId'] ?? map['project_step_id']) as String?,
    imageType: map['imageType'] as String? ?? 'reference',
    originalFilename: map['originalFilename'] as String?,
    contentType: map['contentType'] as String?,
    fileSize: (map['fileSize'] as num?)?.toInt(),
    imageUrl: map['imageUrl'] as String? ?? map['contentUrl'] as String?,
  );
}

class PaintingScheme {
  const PaintingScheme({
    required this.id,
    required this.name,
    this.description,
    this.previewUrl,
    this.steps = const [],
    this.stepCount,
  });

  final String id;
  final String name;
  final String? description;
  final String? previewUrl;
  final List<PaintingSchemeStep> steps;
  final int? stepCount;

  factory PaintingScheme.fromMap(Map<String, dynamic> map) => PaintingScheme(
    id: map['id'] as String,
    name: map['name'] as String,
    description: map['description'] as String?,
    previewUrl: map['previewUrl'] as String? ?? map['preview_url'] as String?,
    steps: (map['steps'] as List? ?? map['painting_scheme_steps'] as List? ?? const [])
        .whereType<Map<String, dynamic>>()
        .map(PaintingSchemeStep.fromMap)
        .toList(),
    stepCount: (map['stepCount'] as num?)?.toInt(),
  );

  PaintingScheme withPreviewUrl(String? url) => PaintingScheme(
    id: id,
    name: name,
    description: description,
    previewUrl: url,
    steps: steps,
    stepCount: stepCount,
  );

  PaintingScheme copyWith({
    String? name,
    String? description,
    String? previewUrl,
    List<PaintingSchemeStep>? steps,
    int? stepCount,
    bool clearDescription = false,
    bool clearPreview = false,
  }) => PaintingScheme(
    id: id,
    name: name ?? this.name,
    description: clearDescription ? null : description ?? this.description,
    previewUrl: clearPreview ? null : previewUrl ?? this.previewUrl,
    steps: steps ?? this.steps,
    stepCount: stepCount ?? this.stepCount,
  );
}

class PaintingSchemeStep {
  const PaintingSchemeStep({
    required this.id,
    required this.schemeId,
    required this.stepOrder,
    required this.title,
    required this.description,
    this.paints = const [],
  });

  final String id;
  final String schemeId;
  final int stepOrder;
  final String title;
  final String description;
  final List<CatalogPaint> paints;

  factory PaintingSchemeStep.fromMap(Map<String, dynamic> map) {
    final paintRows = map['paints'] ?? map['painting_scheme_step_paints'];
    final paints = paintRows is List
        ? paintRows
              .whereType<Map<String, dynamic>>()
              .map((row) {
                final nestedPaint = row['paints'];
                return nestedPaint is Map<String, dynamic> ? nestedPaint : row;
              })
              .map(CatalogPaint.fromMap)
              .toList()
        : <CatalogPaint>[];
    return PaintingSchemeStep(
        id: map['id'] as String,
        schemeId: map['schemeId'] as String? ?? map['scheme_id'] as String,
        stepOrder:
            ((map['stepOrder'] ?? map['step_order']) as num).toInt(),
        title: map['title'] as String,
        description: map['description'] as String? ?? '',
        paints: paints,
      );
  }
}

class ProjectStep {
  const ProjectStep({
    this.id,
    required this.projectId,
    required this.stepOrder,
    required this.title,
    required this.instructions,
    this.isCompleted = false,
    this.paints = const [],
  });

  final String? id;
  final String projectId;
  final int stepOrder;
  final String title;
  final String instructions;
  final bool isCompleted;
  final List<CatalogPaint> paints;

  factory ProjectStep.fromMap(Map<String, dynamic> map) {
    final orderValue = map['stepOrder'] ?? map['step_order'];
    if (orderValue is! num) {
      throw const FormatException('Project step has an invalid order.');
    }
    final paintRows = map['paints'] ?? map['step_paints'];
    final paints = paintRows is List
        ? paintRows
              .whereType<Map<String, dynamic>>()
              .map((row) {
                final nestedPaint = row['paints'];
                return nestedPaint is Map<String, dynamic>
                    ? nestedPaint
                    : row;
              })
              .map(CatalogPaint.fromMap)
              .toList()
        : <CatalogPaint>[];

    return ProjectStep(
      id: map['id'] as String?,
      projectId: map['projectId'] as String? ?? map['project_id'] as String,
      stepOrder: orderValue.toInt(),
      title: map['title'] as String? ?? 'Untitled step',
      instructions: map['instructions'] as String? ?? '',
      isCompleted:
          map['isCompleted'] as bool? ?? map['is_completed'] as bool? ?? false,
      paints: paints,
    );
  }

  ProjectStep copyWith({bool? isCompleted, List<CatalogPaint>? paints}) =>
      ProjectStep(
        id: id,
        projectId: projectId,
        stepOrder: stepOrder,
        title: title,
        instructions: instructions,
        isCompleted: isCompleted ?? this.isCompleted,
        paints: paints ?? this.paints,
      );

  Map<String, dynamic> toInsertMap() => {
    'project_id': projectId,
    'step_order': stepOrder,
    'title': title,
    'instructions': instructions,
  };

  Map<String, dynamic> toUpdateMap() => {
    'title': title,
    'instructions': instructions,
  };
}

enum PaintStatus { owned, wanted, missing }

class PaintEntry {
  const PaintEntry({
    required this.name,
    required this.brand,
    required this.type,
    required this.color,
    required this.status,
  });

  final String name;
  final String brand;
  final String type;
  final Color color;
  final PaintStatus status;
}

class PaintBrand {
  const PaintBrand({
    required this.id,
    required this.name,
    this.color,
    this.logoPath,
    this.logoUrl,
  });

  final String id;
  final String name;
  final Color? color;
  final String? logoPath;
  final String? logoUrl;

  PaintBrand withLogoUrl(String? url) => PaintBrand(
    id: id,
    name: name,
    color: color,
    logoPath: logoPath,
    logoUrl: url,
  );

  factory PaintBrand.fromMap(Map<String, dynamic> map) {
    final paintRows = map['paints'];
    Color? color = parsePaintColor(
      map['representativeHexColor'] as String? ??
          map['representative_hex_color'] as String?,
    );
    if (paintRows is List) {
      for (final row in paintRows) {
        if (row is Map<String, dynamic>) {
          color ??= parsePaintColor(row['hex_color']);
          if (color != null) break;
        }
      }
    }

    return PaintBrand(
      id: map['id'] as String,
      name: map['name'] as String? ?? 'Unknown brand',
      color: color,
      logoPath: map['logoPath'] as String? ?? map['logo_path'] as String?,
    );
  }
}

class PaintRange {
  const PaintRange({
    required this.id,
    required this.brandId,
    required this.name,
  });

  final String id;
  final String brandId;
  final String name;

  factory PaintRange.fromMap(Map<String, dynamic> map) => PaintRange(
    id: map['id'] as String,
    brandId: map['brandId'] as String? ?? map['brand_id'] as String,
    name: map['name'] as String,
  );
}

class CatalogPaint {
  const CatalogPaint({
    required this.id,
    required this.name,
    this.brandId,
    this.brandName,
    this.rangeId,
    this.rangeName,
    this.paintType,
    this.hexColor,
    this.userStatus = PaintOwnershipStatus.unowned,
  });

  final String id;
  final String name;
  final String? brandId;
  final String? brandName;
  final String? rangeId;
  final String? rangeName;
  final String? paintType;
  final String? hexColor;
  final PaintOwnershipStatus userStatus;

  Color? get color => parsePaintColor(hexColor);

  factory CatalogPaint.fromMap(Map<String, dynamic> map) {
    final userPaints = map['user_paints'];
    final statusRow = userPaints is List && userPaints.isNotEmpty
        ? userPaints.first
        : null;
    final statusValue =
        map['userStatus'] ??
        map['status'] ??
        (statusRow is Map<String, dynamic> ? statusRow['status'] : null);
    final brandRow = map['brand'] ?? map['paint_brands'];
    final rangeRow = map['range'] ?? map['paintRange'] ?? map['paint_range'];

    return CatalogPaint(
      id: map['id'] as String,
      name: map['name'] as String? ?? 'Unnamed paint',
      brandId:
          map['brandId'] as String? ??
          map['brand_id'] as String? ??
          (brandRow is Map<String, dynamic> ? brandRow['id'] as String? : null),
      brandName: brandRow is Map<String, dynamic>
          ? brandRow['name'] as String?
          : null,
      rangeId: rangeRow is Map<String, dynamic>
          ? rangeRow['id'] as String?
          : null,
      rangeName: rangeRow is Map<String, dynamic>
          ? rangeRow['name'] as String?
          : null,
      paintType: map['paintType'] as String? ?? map['paint_type'] as String?,
      hexColor: map['hexColor'] as String? ?? map['hex_color'] as String?,
      userStatus: PaintOwnershipStatus.fromDatabase(statusValue),
    );
  }

  CatalogPaint withUserStatus(PaintOwnershipStatus status) => CatalogPaint(
    id: id,
    name: name,
    brandId: brandId,
    brandName: brandName,
    rangeId: rangeId,
    rangeName: rangeName,
    paintType: paintType,
    hexColor: hexColor,
    userStatus: status,
  );
}

enum PaintOwnershipStatus {
  unowned,
  owned,
  wanted;

  static PaintOwnershipStatus fromDatabase(Object? value) =>
      switch (value?.toString().toLowerCase()) {
        'owned' => PaintOwnershipStatus.owned,
        'wanted' => PaintOwnershipStatus.wanted,
        _ => PaintOwnershipStatus.unowned,
      };

  String? get databaseValue => switch (this) {
    PaintOwnershipStatus.unowned => null,
    PaintOwnershipStatus.owned => 'owned',
    PaintOwnershipStatus.wanted => 'wanted',
  };
}

Color? parsePaintColor(String? value) {
  if (value == null) return null;
  final hex = value.trim().replaceFirst('#', '');
  if (!RegExp(r'^[0-9A-Fa-f]{6}$').hasMatch(hex)) return null;
  return Color(int.parse('FF$hex', radix: 16));
}
