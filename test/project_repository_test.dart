import 'dart:typed_data';

import 'package:flutter_test/flutter_test.dart';

import 'package:paint_app/data/models.dart';
import 'package:paint_app/features/projects/project_repository.dart';
import 'package:paint_app/services/api_client.dart';

void main() {
  late _FakeApiClient apiClient;
  late BackendProjectRepository repository;

  setUp(() {
    apiClient = _FakeApiClient();
    repository = BackendProjectRepository(apiClient);
  });

  test(
    'loads project details and step counts from authenticated API',
    () async {
      apiClient.listResponses['/api/projects'] = [_projectJson];
      apiClient.objectResponses['/api/projects/project-1'] = _projectJson;

      final projects = await repository.getProjects();
      final project = await repository.getProject('project-1');

      expect(apiClient.lastListPath, '/api/projects');
      expect(apiClient.lastListAuthenticated, isTrue);
      expect(projects.single.name, 'Iron Sentinel');
      expect(projects.single.completedStepCount, 1);
      expect(projects.single.totalStepCount, 2);
      expect(apiClient.lastGetPath, '/api/projects/project-1');
      expect(apiClient.lastGetAuthenticated, isTrue);
      expect(
        project.lastStepCompletedAt,
        DateTime.parse('2026-11-18T12:00:00Z'),
      );
    },
  );

  test('creates and updates projects without sending a user ID', () async {
    apiClient.postResponse = _projectJson;
    apiClient.putResponse = _projectJson;
    final project = PaintingProject.fromMap({
      'name': 'Iron Sentinel',
      'subject': 'Dreadnought',
      'status': 'planned',
      'progress': 0,
      'sourceSchemeId': 'scheme-1',
    });

    await repository.createProject(project);
    expect(apiClient.lastPostPath, '/api/projects');
    expect(apiClient.lastPostAuthenticated, isTrue);
    expect(apiClient.lastPostBody, {
      'name': 'Iron Sentinel',
      'subject': 'Dreadnought',
      'sourceSchemeId': 'scheme-1',
    });

    final existing = PaintingProject.fromMap(_projectJson);
    await repository.updateProject(existing);
    expect(apiClient.lastPutPath, '/api/projects/project-1');
    expect(apiClient.lastPutAuthenticated, isTrue);
    expect(apiClient.lastPutBody, {
      'name': 'Iron Sentinel',
      'subject': 'Dreadnought',
      'status': 'in_progress',
      'progress': 0.5,
    });
  });

  test(
    'loads steps and persists completion, paint links, and ordering',
    () async {
      apiClient.listResponses['/api/projects/project-1/steps'] = [
        _stepJson,
        {..._stepJson, 'id': 'step-2', 'stepOrder': 2, 'title': 'Shade'},
      ];
      apiClient.putResponse = {
        'steps': [
          {..._stepJson, 'id': 'step-2', 'title': 'Shade', 'stepOrder': 1},
          {..._stepJson, 'stepOrder': 2},
        ],
      };

      final steps = await repository.getProjectSteps('project-1');
      expect(steps.first.paints.single.name, 'Mephiston Red');
      expect(steps.first.isCompleted, isTrue);
      expect(apiClient.lastListAuthenticated, isTrue);

      await repository.setProjectStepCompleted(steps.first, isCompleted: false);
      expect(
        apiClient.lastPutPath,
        '/api/projects/project-1/steps/step-1/completion',
      );
      expect(apiClient.lastPutBody, {'isCompleted': false});

      await repository.setProjectStepPaints(steps.first, const []);
      expect(
        apiClient.lastPutPath,
        '/api/projects/project-1/steps/step-1/paints',
      );
      expect(apiClient.lastPutBody, {'paintIds': <String>[]});

      final reordered = await repository.reorderProjectSteps('project-1', [
        'step-2',
        'step-1',
      ]);
      expect(apiClient.lastPutPath, '/api/projects/project-1/steps/reorder');
      expect(apiClient.lastPutBody, {
        'orderedStepIds': ['step-2', 'step-1'],
      });
      expect(reordered.map((step) => step.stepOrder), [1, 2]);
      expect(reordered.first.id, 'step-2');
    },
  );

  test(
    'creates, edits, and deletes steps through authenticated endpoints',
    () async {
      apiClient.postResponse = _stepJson;
      apiClient.putResponse = _stepJson;
      final step = await repository.createProjectStep(
        projectId: 'project-1',
        title: 'Basecoat',
        instructions: 'Apply basecoat.',
      );
      expect(apiClient.lastPostPath, '/api/projects/project-1/steps');
      expect(apiClient.lastPostBody, {
        'title': 'Basecoat',
        'instructions': 'Apply basecoat.',
      });
      expect(step.id, 'step-1');

      await repository.updateProjectStep(step);
      expect(apiClient.lastPutPath, '/api/projects/project-1/steps/step-1');

      await repository.deleteProjectStep(step);
      expect(apiClient.lastDeletePath, '/api/projects/project-1/steps/step-1');
      expect(apiClient.lastDeleteAuthenticated, isTrue);
    },
  );

  test(
    'keeps API network errors available to project error handling',
    () async {
      apiClient.error = const ApiException(
        message: 'Could not connect.',
        isNetworkFailure: true,
      );

      await expectLater(repository.getProjects(), throwsA(isA<ApiException>()));
      expect(projectErrorMessage(apiClient.error!), contains('server'));
    },
  );
}

const _projectJson = {
  'id': 'project-1',
  'name': 'Iron Sentinel',
  'subject': 'Dreadnought',
  'status': 'in_progress',
  'progress': 0.5,
  'lastStepCompletedAt': '2026-11-18T12:00:00Z',
  'completedStepCount': 1,
  'totalStepCount': 2,
};

const _stepJson = {
  'id': 'step-1',
  'projectId': 'project-1',
  'stepOrder': 1,
  'title': 'Basecoat',
  'instructions': 'Apply basecoat.',
  'isCompleted': true,
  'paints': [
    {
      'id': 'paint-1',
      'name': 'Mephiston Red',
      'paintType': 'Base',
      'hexColor': '#C1232A',
      'brand': {'id': 'brand-1', 'name': 'Citadel'},
    },
  ],
};

class _FakeApiClient implements ApiClient {
  final Map<String, List<Map<String, dynamic>>> listResponses = {};
  final Map<String, Map<String, dynamic>> objectResponses = {};
  Object? error;
  String? lastGetPath;
  String? lastListPath;
  String? lastPostPath;
  String? lastPutPath;
  String? lastDeletePath;
  Map<String, Object?>? lastPostBody;
  Map<String, Object?>? lastPutBody;
  bool? lastGetAuthenticated;
  bool? lastListAuthenticated;
  bool? lastPostAuthenticated;
  bool? lastPutAuthenticated;
  bool? lastDeleteAuthenticated;
  Map<String, dynamic> postResponse = {};
  Map<String, dynamic> putResponse = {};

  void _throwIfNeeded() {
    if (error case final requestError?) throw requestError;
  }

  @override
  Future<Uint8List> getBytes(String path, {bool authenticated = false}) async =>
      Uint8List(0);

  @override
  Future<Map<String, dynamic>> getJson(
    String path, {
    bool authenticated = false,
  }) async {
    lastGetPath = path;
    lastGetAuthenticated = authenticated;
    _throwIfNeeded();
    return objectResponses[path] ?? {};
  }

  @override
  Future<List<Map<String, dynamic>>> getListJson(
    String path, {
    bool authenticated = false,
  }) async {
    lastListPath = path;
    lastListAuthenticated = authenticated;
    _throwIfNeeded();
    return listResponses[path] ?? [];
  }

  @override
  Future<Map<String, dynamic>> postJson(
    String path, {
    required Map<String, Object?> body,
    bool authenticated = false,
  }) async {
    lastPostPath = path;
    lastPostBody = body;
    lastPostAuthenticated = authenticated;
    _throwIfNeeded();
    return postResponse;
  }

  @override
  Future<Map<String, dynamic>> postMultipart(
    String path, {
    required Uint8List bytes,
    required String filename,
    bool authenticated = false,
  }) async => postResponse;

  @override
  Future<Map<String, dynamic>> putJson(
    String path, {
    required Map<String, Object?> body,
    bool authenticated = false,
  }) async {
    lastPutPath = path;
    lastPutBody = body;
    lastPutAuthenticated = authenticated;
    _throwIfNeeded();
    return putResponse;
  }

  @override
  Future<Map<String, dynamic>> putMultipart(
    String path, {
    required Uint8List bytes,
    required String filename,
    bool authenticated = false,
  }) async => putResponse;

  @override
  Future<void> deleteJson(String path, {bool authenticated = false}) async {
    lastDeletePath = path;
    lastDeleteAuthenticated = authenticated;
    _throwIfNeeded();
  }
}
