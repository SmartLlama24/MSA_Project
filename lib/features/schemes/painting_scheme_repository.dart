import 'dart:typed_data';

import 'package:image_picker/image_picker.dart';

import '../../data/models.dart';
import '../../services/api_client.dart';
import '../paints/paint_repository.dart';

const maxSchemePreviewBytes = 10 * 1024 * 1024;

abstract interface class PaintingSchemeRepository {
  Future<List<PaintingScheme>> getSchemes();

  Future<PaintingScheme> getScheme(String schemeId);

  Future<Uint8List> getPreviewBytes(String previewUrl);

  Future<PaintingScheme> createScheme({
    required String name,
    String? description,
    XFile? previewImage,
  });

  Future<PaintingScheme> updateScheme({
    required PaintingScheme scheme,
    required String name,
    String? description,
    XFile? previewImage,
    bool removePreview = false,
  });

  Future<void> deleteScheme(PaintingScheme scheme);

  Future<PaintingScheme> duplicateScheme(PaintingScheme scheme);

  Future<PaintingSchemeStep> createStep({
    required String schemeId,
    required String title,
    required String description,
  });

  Future<void> updateStep(PaintingSchemeStep step);

  Future<void> deleteStep(PaintingSchemeStep step);

  Future<void> setStepPaints(
    PaintingSchemeStep step,
    List<CatalogPaint> paints,
  );

  Future<List<PaintingSchemeStep>> reorderSteps(
    String schemeId,
    List<String> orderedStepIds,
  );

  Future<String> createProjectFromScheme({
    required String name,
    required String subject,
    required String schemeId,
  });
}

abstract interface class SchemePreviewPicker {
  Future<XFile?> pickPreviewImage();
}

class DeviceSchemePreviewPicker implements SchemePreviewPicker {
  DeviceSchemePreviewPicker({ImagePicker? picker})
    : _picker = picker ?? ImagePicker();

  final ImagePicker _picker;

  @override
  Future<XFile?> pickPreviewImage() => _picker.pickImage(
    source: ImageSource.gallery,
    imageQuality: 85,
    maxWidth: 1920,
    maxHeight: 1920,
  );
}

class BackendPaintingSchemeRepository implements PaintingSchemeRepository {
  const BackendPaintingSchemeRepository(
    this._apiClient, {
    required this.paintRepository,
  });

  final ApiClient _apiClient;
  final PaintRepository paintRepository;

  @override
  Future<List<PaintingScheme>> getSchemes() async {
    final rows = await _apiClient.getListJson(
      '/api/painting-schemes',
      authenticated: true,
    );
    final schemes = rows.map(PaintingScheme.fromMap).toList();
    return Future.wait(schemes.map(_withPaintStatuses));
  }

  @override
  Future<PaintingScheme> getScheme(String schemeId) async {
    final row = await _apiClient.getJson(
      '/api/painting-schemes/$schemeId',
      authenticated: true,
    );
    return _withPaintStatuses(PaintingScheme.fromMap(row));
  }

  @override
  Future<Uint8List> getPreviewBytes(String previewUrl) =>
      _apiClient.getBytes(previewUrl, authenticated: true);

  Future<PaintingScheme> _withPaintStatuses(PaintingScheme scheme) async {
    final steps = await _loadStepPaintStatuses(scheme.steps);
    return scheme.copyWith(steps: steps);
  }

  Future<List<PaintingSchemeStep>> _loadStepPaintStatuses(
    List<PaintingSchemeStep> steps,
  ) async {
    final paintIds = steps
        .expand((step) => step.paints)
        .map((paint) => paint.id)
        .toSet();
    if (paintIds.isEmpty) return steps;

    final statuses = await paintRepository.getPaintStatuses(paintIds);
    return steps
        .map(
          (step) => PaintingSchemeStep(
            id: step.id,
            schemeId: step.schemeId,
            stepOrder: step.stepOrder,
            title: step.title,
            description: step.description,
            paints: step.paints
                .map(
                  (paint) => paint.withUserStatus(
                    statuses[paint.id] ?? PaintOwnershipStatus.unowned,
                  ),
                )
                .toList(),
          ),
        )
        .toList();
  }

  @override
  Future<PaintingScheme> createScheme({
    required String name,
    String? description,
    XFile? previewImage,
  }) async {
    final row = await _apiClient.postJson(
      '/api/painting-schemes',
      body: {'name': name.trim(), 'description': _trimOrNull(description)},
      authenticated: true,
    );
    var scheme = PaintingScheme.fromMap(row);
    if (previewImage != null) {
      try {
        scheme = await _replacePreview(scheme, previewImage);
      } catch (error, stackTrace) {
        try {
          await deleteScheme(scheme);
        } catch (cleanupError) {
          Error.throwWithStackTrace(
            StateError(
              'Preview creation failed ($error), and its empty scheme record '
              'could not be removed ($cleanupError).',
            ),
            stackTrace,
          );
        }
        Error.throwWithStackTrace(error, stackTrace);
      }
    }
    return _withPaintStatuses(scheme);
  }

  @override
  Future<PaintingScheme> updateScheme({
    required PaintingScheme scheme,
    required String name,
    String? description,
    XFile? previewImage,
    bool removePreview = false,
  }) async {
    final row = await _apiClient.putJson(
      '/api/painting-schemes/${scheme.id}',
      body: {'name': name.trim(), 'description': _trimOrNull(description)},
      authenticated: true,
    );
    var updated = PaintingScheme.fromMap(row);
    if (previewImage != null) {
      updated = await _replacePreview(updated, previewImage);
    } else if (removePreview && scheme.previewUrl != null) {
      await _apiClient.deleteJson(
        '/api/painting-schemes/${scheme.id}/preview',
        authenticated: true,
      );
      updated = updated.copyWith(clearPreview: true);
    } else {
      updated = updated.copyWith(previewUrl: scheme.previewUrl);
    }
    return _withPaintStatuses(updated);
  }

  Future<PaintingScheme> _replacePreview(
    PaintingScheme scheme,
    XFile image,
  ) async {
    final bytes = await image.readAsBytes();
    return _replacePreviewBytes(scheme, bytes, image.name);
  }

  Future<PaintingScheme> _replacePreviewBytes(
    PaintingScheme scheme,
    Uint8List bytes,
    String filename,
  ) async {
    if (bytes.isEmpty || bytes.length > maxSchemePreviewBytes) {
      throw ArgumentError('Choose an image between 1 byte and 10 MB.');
    }
    final response = await _apiClient.putMultipart(
      '/api/painting-schemes/${scheme.id}/preview',
      bytes: bytes,
      filename: filename,
      authenticated: true,
    );
    return PaintingScheme.fromMap(response);
  }

  @override
  Future<void> deleteScheme(PaintingScheme scheme) => _apiClient.deleteJson(
    '/api/painting-schemes/${scheme.id}',
    authenticated: true,
  );

  @override
  Future<PaintingScheme> duplicateScheme(PaintingScheme scheme) async {
    final original = await getScheme(scheme.id);
    final copy = await createScheme(
      name: '${original.name} (copy)',
      description: original.description,
    );
    try {
      for (final step in original.steps) {
        final copiedStep = await createStep(
          schemeId: copy.id,
          title: step.title,
          description: step.description,
        );
        await setStepPaints(copiedStep, step.paints);
      }
      if (original.previewUrl != null) {
        final bytes = await getPreviewBytes(original.previewUrl!);
        await _replacePreviewBytes(copy, bytes, 'scheme-preview');
      }
      return await getScheme(copy.id);
    } catch (error, stackTrace) {
      try {
        await deleteScheme(copy);
      } catch (cleanupError) {
        Error.throwWithStackTrace(
          StateError(
            'Scheme duplication failed ($error), and its partial copy '
            'could not be removed ($cleanupError).',
          ),
          stackTrace,
        );
      }
      Error.throwWithStackTrace(error, stackTrace);
    }
  }

  @override
  Future<PaintingSchemeStep> createStep({
    required String schemeId,
    required String title,
    required String description,
  }) async {
    final row = await _apiClient.postJson(
      '/api/painting-schemes/$schemeId/steps',
      body: {'title': title.trim(), 'description': description.trim()},
      authenticated: true,
    );
    return PaintingSchemeStep.fromMap(row);
  }

  @override
  Future<void> updateStep(PaintingSchemeStep step) async {
    await _apiClient.putJson(
      '/api/painting-schemes/${step.schemeId}/steps/${step.id}',
      body: {'title': step.title.trim(), 'description': step.description.trim()},
      authenticated: true,
    );
  }

  @override
  Future<void> deleteStep(PaintingSchemeStep step) => _apiClient.deleteJson(
    '/api/painting-schemes/${step.schemeId}/steps/${step.id}',
    authenticated: true,
  );

  @override
  Future<void> setStepPaints(
    PaintingSchemeStep step,
    List<CatalogPaint> paints,
  ) async {
    await _apiClient.putJson(
      '/api/painting-schemes/${step.schemeId}/steps/${step.id}/paints',
      body: {'paintIds': paints.map((paint) => paint.id).toList()},
      authenticated: true,
    );
  }

  @override
  Future<List<PaintingSchemeStep>> reorderSteps(
    String schemeId,
    List<String> orderedStepIds,
  ) async {
    final response = await _apiClient.putJson(
      '/api/painting-schemes/$schemeId/steps/reorder',
      body: {'orderedStepIds': orderedStepIds},
      authenticated: true,
    );
    final rows = response['steps'];
    if (rows is! List) {
      throw const ApiException(
        message: 'The server returned an unexpected scheme step order response.',
      );
    }
    final steps = rows
        .whereType<Map<String, dynamic>>()
        .map(PaintingSchemeStep.fromMap)
        .toList();
    return _loadStepPaintStatuses(steps);
  }

  @override
  Future<String> createProjectFromScheme({
    required String name,
    required String subject,
    required String schemeId,
  }) async {
    final response = await _apiClient.postJson(
      '/api/projects/from-scheme',
      body: {
        'name': name.trim(),
        'subject': subject.trim(),
        'schemeId': schemeId,
      },
      authenticated: true,
    );
    final projectId = response['id'];
    if (projectId is! String || projectId.isEmpty) {
      throw const FormatException('The server did not return a project ID.');
    }
    return projectId;
  }
}

String? _trimOrNull(String? value) {
  final trimmed = value?.trim();
  return trimmed == null || trimmed.isEmpty ? null : trimmed;
}

String paintingSchemeErrorMessage(Object error) {
  if (error is StateError) {
    return 'Your session has expired. Sign in again and retry.';
  }
  if (error is ArgumentError) {
    return error.message?.toString() ?? error.toString();
  }
  if (error is ApiException) return error.message;
  return 'Something went wrong while managing painting schemes.';
}
