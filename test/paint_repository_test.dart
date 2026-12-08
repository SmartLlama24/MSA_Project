import 'dart:typed_data';

import 'package:flutter_test/flutter_test.dart';

import 'package:paint_app/data/models.dart';
import 'package:paint_app/features/paints/paint_repository.dart';
import 'package:paint_app/services/api_client.dart';

void main() {
  late _FakeApiClient apiClient;
  late _FakeBrandLogoProvider logoProvider;
  late BackendPaintRepository repository;

  setUp(() {
    apiClient = _FakeApiClient();
    logoProvider = _FakeBrandLogoProvider();
    repository = BackendPaintRepository(
      apiClient: apiClient,
      brandLogoProvider: logoProvider,
    );
  });

  test('loads the brand catalog from Spring and resolves logo URLs', () async {
    apiClient.listResponses['/api/paint-brands'] = [_brandJson];

    final brands = await repository.getBrands();
    final logoUrls = await repository.getBrandLogoUrls(brands);

    expect(apiClient.lastListPath, '/api/paint-brands');
    expect(brands.single.name, 'Citadel');
    expect(brands.single.logoPath, 'citadel/logo.png');
    expect(brands.single.color, isNotNull);
    expect(logoProvider.requestedBrands, brands);
    expect(logoUrls['brand-1'], 'https://api.example/brand-1');
  });

  test('loads paint ranges for the selected brand from Spring', () async {
    apiClient.listResponses['/api/paint-brands/brand-1/ranges'] = [
      {'id': 'range-1', 'brandId': 'brand-1', 'name': 'Citadel Colour'},
    ];

    final ranges = await repository.getPaintRangesForBrand('brand-1');

    expect(apiClient.lastListPath, '/api/paint-brands/brand-1/ranges');
    expect(ranges.single.id, 'range-1');
    expect(ranges.single.brandId, 'brand-1');
    expect(ranges.single.name, 'Citadel Colour');
  });

  test(
    'loads catalog paints and merges authenticated ownership status',
    () async {
      const search = 'red wash';
      const catalogPath =
          '/api/paints?brandId=brand-1&rangeId=range-1&search=red+wash';
      apiClient.listResponses[catalogPath] = [_paintJson];
      apiClient.listResponses['/api/user/paints'] = [_userPaintJson];

      final paints = await repository.getPaintsForBrand(
        'brand-1',
        rangeId: 'range-1',
        search: search,
      );

      expect(apiClient.lastListPath, '/api/user/paints');
      expect(apiClient.listRequests, contains(catalogPath));
      expect(apiClient.lastListAuthenticated, isTrue);
      expect(paints.single.name, 'Mephiston Red');
      expect(paints.single.brandName, 'Citadel');
      expect(paints.single.rangeId, 'range-1');
      expect(paints.single.rangeName, 'Game Color');
      expect(paints.single.userStatus, PaintOwnershipStatus.owned);
    },
  );

  test(
    'searches and filters the shared catalog without authentication',
    () async {
      apiClient.listResponses['/api/paints?search=metallic'] = [_paintJson];

      final paints = await repository.getCatalogPaints(search: ' metallic ');

      expect(apiClient.lastListPath, '/api/paints?search=metallic');
      expect(apiClient.lastListAuthenticated, isFalse);
      expect(paints.single.paintType, 'Base');
    },
  );

  test('retrieves a paint detail object', () async {
    apiClient.objectResponses['/api/paints/paint-1'] = _paintJson;

    final paint = await repository.getPaintDetails('paint-1');

    expect(apiClient.lastGetPath, '/api/paints/paint-1');
    expect(paint.id, 'paint-1');
    expect(paint.hexColor, '#C1232A');
  });

  test('filters current-user collection by status', () async {
    apiClient.listResponses['/api/user/paints?status=WANTED'] = [
      {..._userPaintJson, 'status': 'WANTED'},
    ];

    final paints = await repository.getUserPaints(
      status: PaintOwnershipStatus.wanted,
    );

    expect(apiClient.lastListPath, '/api/user/paints?status=WANTED');
    expect(apiClient.lastListAuthenticated, isTrue);
    expect(paints.single.userStatus, PaintOwnershipStatus.wanted);
  });

  test('updates owned and wanted status and removes unowned records', () async {
    await repository.setPaintStatus('paint-1', PaintOwnershipStatus.owned);
    expect(apiClient.lastPutPath, '/api/user/paints/paint-1');
    expect(apiClient.lastPutBody, {'status': 'OWNED'});
    expect(apiClient.lastPutAuthenticated, isTrue);

    await repository.setPaintStatus('paint-1', PaintOwnershipStatus.wanted);
    expect(apiClient.lastPutBody, {'status': 'WANTED'});

    await repository.setPaintStatus('paint-1', PaintOwnershipStatus.unowned);
    expect(apiClient.lastDeletePath, '/api/user/paints/paint-1');
    expect(apiClient.lastDeleteAuthenticated, isTrue);
  });

  test(
    'returns an empty status map without requesting ownership when no IDs',
    () async {
      expect(await repository.getPaintStatuses({}), isEmpty);
      expect(apiClient.lastListPath, isNull);
    },
  );

  test('preserves API errors for the UI error message', () async {
    apiClient.error = const ApiException(
      message: 'Backend unavailable.',
      isNetworkFailure: true,
    );

    await expectLater(repository.getBrands(), throwsA(isA<ApiException>()));
    expect(
      paintRepositoryErrorMessage(apiClient.error!),
      contains('connection'),
    );
  });
}

const _brandJson = {
  'id': 'brand-1',
  'name': 'Citadel',
  'logoPath': 'citadel/logo.png',
  'representativeHexColor': '#C1232A',
};

const _paintJson = {
  'id': 'paint-1',
  'name': 'Mephiston Red',
  'paintType': 'Base',
  'hexColor': '#C1232A',
  'brand': {'id': 'brand-1', 'name': 'Citadel'},
  'range': {'id': 'range-1', 'name': 'Game Color'},
};

const _userPaintJson = {
  'paintId': 'paint-1',
  'status': 'OWNED',
  'createdAt': '2026-01-01T12:00:00Z',
  'updatedAt': '2026-01-01T12:00:00Z',
  'paint': _paintJson,
};

class _FakeApiClient implements ApiClient {
  final Map<String, List<Map<String, dynamic>>> listResponses = {};
  final Map<String, Map<String, dynamic>> objectResponses = {};
  Object? error;
  String? lastGetPath;
  String? lastListPath;
  String? lastPutPath;
  String? lastDeletePath;
  Map<String, Object?>? lastPutBody;
  bool? lastListAuthenticated;
  bool? lastPutAuthenticated;
  bool? lastDeleteAuthenticated;
  final List<String> listRequests = [];

  @override
  Future<Uint8List> getBytes(String path, {bool authenticated = false}) async =>
      Uint8List(0);

  @override
  Future<Map<String, dynamic>> getJson(
    String path, {
    bool authenticated = false,
  }) async {
    lastGetPath = path;
    if (error case final requestError?) throw requestError;
    return objectResponses[path] ?? {};
  }

  @override
  Future<List<Map<String, dynamic>>> getListJson(
    String path, {
    bool authenticated = false,
  }) async {
    lastListPath = path;
    lastListAuthenticated = authenticated;
    listRequests.add(path);
    if (error case final requestError?) throw requestError;
    return listResponses[path] ?? [];
  }

  @override
  Future<Map<String, dynamic>> postJson(
    String path, {
    required Map<String, Object?> body,
    bool authenticated = false,
  }) async => {};

  @override
  Future<Map<String, dynamic>> postMultipart(
    String path, {
    required Uint8List bytes,
    required String filename,
    bool authenticated = false,
  }) async => {};

  @override
  Future<Map<String, dynamic>> putJson(
    String path, {
    required Map<String, Object?> body,
    bool authenticated = false,
  }) async {
    lastPutPath = path;
    lastPutBody = body;
    lastPutAuthenticated = authenticated;
    if (error case final requestError?) throw requestError;
    return {};
  }

  @override
  Future<Map<String, dynamic>> putMultipart(
    String path, {
    required Uint8List bytes,
    required String filename,
    bool authenticated = false,
  }) async => {};

  @override
  Future<void> deleteJson(String path, {bool authenticated = false}) async {
    lastDeletePath = path;
    lastDeleteAuthenticated = authenticated;
    if (error case final requestError?) throw requestError;
  }
}

class _FakeBrandLogoProvider implements BrandLogoProvider {
  List<PaintBrand>? requestedBrands;

  @override
  Future<Map<String, String>> getBrandLogoUrls(List<PaintBrand> brands) async {
    requestedBrands = brands;
    return {
      for (final brand in brands) brand.id: 'https://api.example/${brand.id}',
    };
  }
}
