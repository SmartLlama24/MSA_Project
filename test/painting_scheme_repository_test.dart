import 'dart:typed_data';

import 'package:flutter_test/flutter_test.dart';

import 'package:paint_app/data/models.dart';
import 'package:paint_app/features/paints/paint_repository.dart';
import 'package:paint_app/features/schemes/painting_scheme_repository.dart';
import 'package:paint_app/services/api_client.dart';

void main() {
  group('BackendPaintingSchemeRepository', () {
    late _FakeApiClient apiClient;
    late BackendPaintingSchemeRepository repository;

    setUp(() {
      apiClient = _FakeApiClient();
      repository = BackendPaintingSchemeRepository(
        apiClient,
        paintRepository: _FakePaintRepository(),
      );
    });

    test(
      'loads schemes, ordered steps, and paints through the API client',
      () async {
        apiClient.listResponse = [
          {
            'id': 'scheme-1',
            'name': 'Armor recipe',
            'description': 'A reusable recipe.',
            'previewUrl': null,
            'stepCount': 1,
            'steps': [
              {
                'id': 'step-1',
                'schemeId': 'scheme-1',
                'stepOrder': 1,
                'title': 'Basecoat',
                'description': 'Apply basecoat.',
                'paints': [
                  {
                    'id': 'paint-1',
                    'name': 'Dark Blue',
                    'paintType': 'Base',
                    'hexColor': '123456',
                    'brand': {'id': 'brand-1', 'name': 'Paint Co.'},
                  },
                ],
              },
            ],
          },
        ];
        final paintRepository = _FakePaintRepository()
          ..statuses['paint-1'] = PaintOwnershipStatus.owned;
        repository = BackendPaintingSchemeRepository(
          apiClient,
          paintRepository: paintRepository,
        );

        final schemes = await repository.getSchemes();

        expect(schemes, hasLength(1));
        expect(schemes.single.steps.single.stepOrder, 1);
        expect(
          schemes.single.steps.single.paints.single.brandName,
          'Paint Co.',
        );
        expect(
          schemes.single.steps.single.paints.single.userStatus,
          PaintOwnershipStatus.owned,
        );
        expect(apiClient.calls.single.path, '/api/painting-schemes');
        expect(apiClient.calls.single.authenticated, isTrue);
      },
    );

    test('returns the saved order returned by the backend', () async {
      apiClient.putResponse = {
        'steps': [
          _stepJson(id: 'step-2', order: 1),
          _stepJson(id: 'step-1', order: 2),
        ],
      };

      final steps = await repository.reorderSteps('scheme-1', [
        'step-2',
        'step-1',
      ]);

      expect(steps.map((step) => step.id), ['step-2', 'step-1']);
      expect(steps.map((step) => step.stepOrder), [1, 2]);
      expect(apiClient.calls.single.method, 'PUT');
      expect(
        apiClient.calls.single.path,
        '/api/painting-schemes/scheme-1/steps/reorder',
      );
      expect(apiClient.calls.single.body, {
        'orderedStepIds': ['step-2', 'step-1'],
      });
      expect(apiClient.calls.single.authenticated, isTrue);
    });

    test(
      'creates a project through the atomic scheme-import endpoint',
      () async {
        apiClient.postResponse = {'id': 'project-1'};

        final projectId = await repository.createProjectFromScheme(
          name: 'My knight',
          subject: 'Knight',
          schemeId: 'scheme-1',
        );

        expect(projectId, 'project-1');
        expect(apiClient.calls.single.path, '/api/projects/from-scheme');
        expect(apiClient.calls.single.body, {
          'name': 'My knight',
          'subject': 'Knight',
          'schemeId': 'scheme-1',
        });
        expect(apiClient.calls.single.authenticated, isTrue);
      },
    );
  });
}

Map<String, dynamic> _stepJson({required String id, required int order}) => {
  'id': id,
  'schemeId': 'scheme-1',
  'stepOrder': order,
  'title': 'Step $id',
  'description': '',
  'paints': <Map<String, Object?>>[],
};

class _FakeApiClient implements ApiClient {
  final List<_ApiCall> calls = [];
  List<Map<String, dynamic>> listResponse = [];
  Map<String, dynamic> getResponse = {};
  Map<String, dynamic> postResponse = {};
  Map<String, dynamic> putResponse = {};
  final Map<String, PaintOwnershipStatus> paintStatuses = {};

  @override
  Future<Uint8List> getBytes(String path, {bool authenticated = false}) async {
    calls.add(_ApiCall('GET_BYTES', path, null, authenticated));
    return Uint8List(0);
  }

  @override
  Future<Map<String, dynamic>> getJson(
    String path, {
    bool authenticated = false,
  }) async {
    calls.add(_ApiCall('GET', path, null, authenticated));
    return getResponse;
  }

  @override
  Future<List<Map<String, dynamic>>> getListJson(
    String path, {
    bool authenticated = false,
  }) async {
    calls.add(_ApiCall('GET', path, null, authenticated));
    return listResponse;
  }

  @override
  Future<Map<String, dynamic>> postJson(
    String path, {
    required Map<String, Object?> body,
    bool authenticated = false,
  }) async {
    calls.add(_ApiCall('POST', path, body, authenticated));
    return postResponse;
  }

  @override
  Future<Map<String, dynamic>> postMultipart(
    String path, {
    required Uint8List bytes,
    required String filename,
    bool authenticated = false,
  }) async {
    calls.add(_ApiCall('POST_MULTIPART', path, null, authenticated));
    return postResponse;
  }

  @override
  Future<Map<String, dynamic>> putJson(
    String path, {
    required Map<String, Object?> body,
    bool authenticated = false,
  }) async {
    calls.add(_ApiCall('PUT', path, body, authenticated));
    return putResponse;
  }

  @override
  Future<Map<String, dynamic>> putMultipart(
    String path, {
    required Uint8List bytes,
    required String filename,
    bool authenticated = false,
  }) async {
    calls.add(_ApiCall('PUT_MULTIPART', path, null, authenticated));
    return putResponse;
  }

  @override
  Future<void> deleteJson(String path, {bool authenticated = false}) async {
    calls.add(_ApiCall('DELETE', path, null, authenticated));
  }
}

class _FakePaintRepository implements PaintRepository {
  final Map<String, PaintOwnershipStatus> statuses = {};

  @override
  Future<Map<String, PaintOwnershipStatus>> getPaintStatuses(
    Set<String> paintIds,
  ) async => {
    for (final id in paintIds) id: statuses[id] ?? PaintOwnershipStatus.unowned,
  };

  @override
  dynamic noSuchMethod(Invocation invocation) => super.noSuchMethod(invocation);
}

class _ApiCall {
  const _ApiCall(this.method, this.path, this.body, this.authenticated);

  final String method;
  final String path;
  final Map<String, Object?>? body;
  final bool authenticated;
}
