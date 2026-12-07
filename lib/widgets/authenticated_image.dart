import 'dart:typed_data';

import 'package:flutter/material.dart';

class AuthenticatedImage extends StatefulWidget {
  const AuthenticatedImage({
    super.key,
    required this.path,
    required this.loadBytes,
    this.width,
    this.height,
    this.fit = BoxFit.cover,
    this.loadingBuilder,
    this.errorBuilder,
  });

  final String path;
  final Future<Uint8List> Function(String path) loadBytes;
  final double? width;
  final double? height;
  final BoxFit fit;
  final Widget Function(BuildContext context)? loadingBuilder;
  final Widget Function(BuildContext context, Object error)? errorBuilder;

  @override
  State<AuthenticatedImage> createState() => _AuthenticatedImageState();
}

class _AuthenticatedImageState extends State<AuthenticatedImage> {
  late Future<Uint8List> _imageBytes;

  @override
  void initState() {
    super.initState();
    _imageBytes = widget.loadBytes(widget.path);
  }

  @override
  void didUpdateWidget(covariant AuthenticatedImage oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.path != widget.path) {
      _imageBytes = widget.loadBytes(widget.path);
    }
  }

  @override
  Widget build(BuildContext context) => FutureBuilder<Uint8List>(
    future: _imageBytes,
    builder: (context, snapshot) {
      if (snapshot.connectionState != ConnectionState.done) {
        return widget.loadingBuilder?.call(context) ??
            const Center(child: CircularProgressIndicator());
      }
      if (snapshot.hasError || !snapshot.hasData) {
        return widget.errorBuilder?.call(
              context,
              snapshot.error ?? StateError('Image data was not returned.'),
            ) ??
            const Center(child: Icon(Icons.broken_image_outlined));
      }
      return Image.memory(
        snapshot.data!,
        width: widget.width,
        height: widget.height,
        fit: widget.fit,
      );
    },
  );
}
