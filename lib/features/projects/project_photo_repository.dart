import 'dart:typed_data';

import 'package:image_picker/image_picker.dart';

import '../../data/models.dart';
import '../../services/api_client.dart';

const maxProjectPhotoBytes = 10 * 1024 * 1024;

abstract interface class ProjectPhotoRepository {
  Future<List<ProjectPhoto>> getProjectPhotos(String projectId);

  Future<ProjectPhoto> uploadPhoto({
    required String projectId,
    required XFile image,
    String? projectStepId,
  });

  Future<void> setCoverPhoto(String projectId, String? photoId);

  Future<void> deletePhoto(ProjectPhoto photo);

  Future<Uint8List> getImageBytes(String imageUrl);
}

abstract interface class ProjectPhotoPicker {
  Future<List<XFile>> pickImages({required bool fromCamera});
}

class DeviceProjectPhotoPicker implements ProjectPhotoPicker {
  DeviceProjectPhotoPicker({ImagePicker? picker})
    : _picker = picker ?? ImagePicker();

  final ImagePicker _picker;

  @override
  Future<List<XFile>> pickImages({required bool fromCamera}) async {
    if (fromCamera) {
      final image = await _picker.pickImage(
        source: ImageSource.camera,
        imageQuality: 85,
        maxWidth: 1920,
        maxHeight: 1920,
      );
      return image == null ? <XFile>[] : [image];
    }
    return _picker.pickMultiImage(
      imageQuality: 85,
      maxWidth: 1920,
      maxHeight: 1920,
    );
  }
}

class BackendProjectPhotoRepository implements ProjectPhotoRepository {
  const BackendProjectPhotoRepository(this._apiClient);

  final ApiClient _apiClient;

  @override
  Future<List<ProjectPhoto>> getProjectPhotos(String projectId) async {
    final rows = await _apiClient.getListJson(
      '/api/projects/$projectId/photos',
      authenticated: true,
    );
    return rows.map(ProjectPhoto.fromMap).toList();
  }

  @override
  Future<ProjectPhoto> uploadPhoto({
    required String projectId,
    required XFile image,
    String? projectStepId,
  }) async {
    final bytes = await image.readAsBytes();
    if (bytes.isEmpty) throw ArgumentError('The selected image is empty.');
    if (bytes.length > maxProjectPhotoBytes) {
      throw ArgumentError('Images must be 10 MB or smaller.');
    }
    _validateImageName(image);
    final path = StringBuffer('/api/projects/$projectId/photos');
    if (projectStepId != null) {
      path.write('?stepId=${Uri.encodeQueryComponent(projectStepId)}');
    }
    final row = await _apiClient.postMultipart(
      path.toString(),
      bytes: bytes,
      filename: image.name,
      authenticated: true,
    );
    return ProjectPhoto.fromMap(row);
  }

  @override
  Future<void> setCoverPhoto(String projectId, String? photoId) async {
    await _apiClient.putJson(
      '/api/projects/$projectId/cover',
      body: {'photoId': photoId},
      authenticated: true,
    );
  }

  @override
  Future<void> deletePhoto(ProjectPhoto photo) => _apiClient.deleteJson(
    '/api/projects/${photo.projectId}/photos/${photo.id}',
    authenticated: true,
  );

  @override
  Future<Uint8List> getImageBytes(String imageUrl) =>
      _apiClient.getBytes(imageUrl, authenticated: true);

  void _validateImageName(XFile image) {
    final mimeType = image.mimeType?.toLowerCase();
    final extension = image.name.split('.').last.toLowerCase();
    final supportedMime = const ['image/jpeg', 'image/png', 'image/webp'];
    final supportedExtension = const ['jpg', 'jpeg', 'png', 'webp'];
    if ((mimeType != null && !supportedMime.contains(mimeType)) ||
        !supportedExtension.contains(extension)) {
      throw ArgumentError('Choose a JPEG, PNG, or WebP image.');
    }
  }
}

String projectPhotoErrorMessage(Object error) {
  if (error is ApiException) {
    if (error.statusCode == 401) {
      return 'Your session has expired. Sign in again and retry.';
    }
    if (error.statusCode == 413) {
      return 'Images must be 10 MB or smaller.';
    }
    if (error.isNetworkFailure) {
      return 'Could not connect to the server. Check your connection and try again.';
    }
    return error.message;
  }
  if (error is ArgumentError) {
    return error.message?.toString() ?? error.toString();
  }
  return 'Could not manage this photo. Please try again.';
}
