// ignore_for_file: prefer_initializing_formals

import '../../app/backend_config.dart';
import '../../data/models.dart';
import '../../services/api_client.dart';

abstract interface class PaintRepository {
  Future<List<PaintBrand>> getBrands();

  Future<PaintBrand> getBrandDetails(String brandId);

  Future<List<PaintRange>> getPaintRangesForBrand(String brandId);

  Future<Map<String, String>> getBrandLogoUrls(List<PaintBrand> brands);

  Future<List<CatalogPaint>> getPaintsForBrand(
    String brandId, {
    String? rangeId,
    String? search,
  });

  Future<CatalogPaint> getPaintDetails(String paintId);

  Future<List<CatalogPaint>> getCatalogPaints({
    String? brandId,
    String? rangeId,
    String? search,
  });

  Future<List<CatalogPaint>> getUserPaints({
    PaintOwnershipStatus? status,
  });

  Future<Map<String, PaintOwnershipStatus>> getPaintStatuses(
    Set<String> paintIds,
  );

  Future<void> setPaintStatus(String paintId, PaintOwnershipStatus status);
}

abstract interface class BrandLogoProvider {
  Future<Map<String, String>> getBrandLogoUrls(List<PaintBrand> brands);
}

class BackendBrandLogoProvider implements BrandLogoProvider {
  const BackendBrandLogoProvider();

  @override
  Future<Map<String, String>> getBrandLogoUrls(List<PaintBrand> brands) async {
    final urls = <String, String>{};
    for (final brand in brands) {
      final path = brand.logoPath?.trim();
      if (path != null && path.isNotEmpty) {
        urls[brand.id] =
            '${BackendConfig.baseUrl}/api/brands/${Uri.encodeComponent(brand.id)}/logo';
      }
    }
    return urls;
  }
}

class BackendPaintRepository implements PaintRepository {
  const BackendPaintRepository({
    required ApiClient apiClient,
    required BrandLogoProvider brandLogoProvider,
  }) : _apiClient = apiClient,
       _brandLogoProvider = brandLogoProvider;

  final ApiClient _apiClient;
  final BrandLogoProvider _brandLogoProvider;

  @override
  Future<List<PaintBrand>> getBrands() async {
    final rows = await _apiClient.getListJson('/api/paint-brands');
    return rows.map(PaintBrand.fromMap).toList();
  }

  @override
  Future<PaintBrand> getBrandDetails(String brandId) async {
    final response = await _apiClient.getJson('/api/paint-brands/$brandId');
    return PaintBrand.fromMap(response);
  }

  @override
  Future<List<PaintRange>> getPaintRangesForBrand(String brandId) async {
    final rows = await _apiClient.getListJson(
      '/api/paint-brands/$brandId/ranges',
    );
    return rows.map(PaintRange.fromMap).toList();
  }

  @override
  Future<Map<String, String>> getBrandLogoUrls(List<PaintBrand> brands) =>
      _brandLogoProvider.getBrandLogoUrls(brands);

  @override
  Future<List<CatalogPaint>> getPaintsForBrand(
    String brandId, {
    String? rangeId,
    String? search,
  }) async {
    final paints = await getCatalogPaints(
      brandId: brandId,
      rangeId: rangeId,
      search: search,
    );
    if (paints.isEmpty) return paints;
    final statuses = await getPaintStatuses(
      paints.map((paint) => paint.id).toSet(),
    );
    return paints
        .map(
          (paint) => paint.withUserStatus(
            statuses[paint.id] ?? PaintOwnershipStatus.unowned,
          ),
        )
        .toList();
  }

  @override
  Future<CatalogPaint> getPaintDetails(String paintId) async {
    final response = await _apiClient.getJson('/api/paints/$paintId');
    return CatalogPaint.fromMap(response);
  }

  @override
  Future<List<CatalogPaint>> getCatalogPaints({
    String? brandId,
    String? rangeId,
    String? search,
  }) async {
    final queryParameters = <String>[];
    if (brandId != null) {
      queryParameters.add('brandId=${Uri.encodeQueryComponent(brandId)}');
    }
    if (rangeId != null) {
      queryParameters.add('rangeId=${Uri.encodeQueryComponent(rangeId)}');
    }
    final normalizedSearch = search?.trim();
    if (normalizedSearch != null && normalizedSearch.isNotEmpty) {
      queryParameters.add(
        'search=${Uri.encodeQueryComponent(normalizedSearch)}',
      );
    }
    final query = queryParameters.isEmpty
        ? ''
        : '?${queryParameters.join('&')}';
    final rows = await _apiClient.getListJson('/api/paints$query');
    return rows.map(CatalogPaint.fromMap).toList();
  }

  @override
  Future<List<CatalogPaint>> getUserPaints({
    PaintOwnershipStatus? status,
  }) async {
    final query = status == null
        ? ''
        : '?status=${Uri.encodeQueryComponent(status.name.toUpperCase())}';
    final rows = await _apiClient.getListJson(
      '/api/user/paints$query',
      authenticated: true,
    );
    return rows.map(_paintFromUserPaint).toList();
  }

  @override
  Future<Map<String, PaintOwnershipStatus>> getPaintStatuses(
    Set<String> paintIds,
  ) async {
    if (paintIds.isEmpty) return {};
    final collection = await getUserPaints();
    return {
      for (final paint in collection)
        if (paintIds.contains(paint.id)) paint.id: paint.userStatus,
    };
  }

  @override
  Future<void> setPaintStatus(
    String paintId,
    PaintOwnershipStatus status,
  ) async {
    final path = '/api/user/paints/$paintId';
    if (status == PaintOwnershipStatus.unowned) {
      await _apiClient.deleteJson(path, authenticated: true);
      return;
    }
    await _apiClient.putJson(
      path,
      body: {'status': status.name.toUpperCase()},
      authenticated: true,
    );
  }

  CatalogPaint _paintFromUserPaint(Map<String, dynamic> response) {
    final paint = response['paint'];
    if (paint is! Map<String, dynamic>) {
      throw const FormatException('User paint response has no paint details.');
    }
    return CatalogPaint.fromMap({
      ...paint,
      'userStatus': response['status'],
    });
  }
}

String paintRepositoryErrorMessage(Object error) {
  if (error is ApiException) {
    if (error.statusCode == 401) {
      return 'Your session has expired. Sign in again and retry.';
    }
    if (error.isNetworkFailure) {
      return 'Could not connect to the paint catalog. Check your connection and try again.';
    }
    return error.message;
  }
  if (error is StateError) {
    return 'Your session has expired. Sign in again and retry.';
  }
  return 'Something went wrong while loading paints. Please try again.';
}
