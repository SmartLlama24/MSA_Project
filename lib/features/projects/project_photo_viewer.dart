import 'dart:typed_data';

import 'package:flutter/material.dart';

import '../../app/app_theme.dart';
import '../../data/models.dart';
import '../../widgets/authenticated_image.dart';

class ProjectPhotoViewer extends StatelessWidget {
  const ProjectPhotoViewer({
    super.key,
    required this.photo,
    required this.loadImageBytes,
  });

  final ProjectPhoto photo;
  final Future<Uint8List> Function(String) loadImageBytes;

  @override
  Widget build(BuildContext context) => Scaffold(
    backgroundColor: context.photoViewerBackground,
    appBar: AppBar(
      backgroundColor: context.photoViewerBackground,
      title: Text(photo.createdAt.toLocal().toString().split('.').first),
    ),
    body: Center(
      child: InteractiveViewer(
        minScale: 0.8,
        maxScale: 5,
        child: photo.imageUrl == null
            ? Icon(
                Icons.broken_image_outlined,
                color: context.isDarkTheme
                    ? context.appPalette.mutedText
                    : Colors.white,
                size: 56,
              )
            : AuthenticatedImage(
          path: photo.imageUrl!,
          loadBytes: loadImageBytes,
          fit: BoxFit.contain,
          loadingBuilder: (context) {
            return Center(
              child: CircularProgressIndicator(
                color: context.appPalette.accent,
              ),
            );
          },
          errorBuilder: (context, error) {
            return Icon(
              Icons.broken_image_outlined,
              color: context.appPalette.mutedText,
              size: 56,
            );
          },
        ),
      ),
    ),
  );
}
