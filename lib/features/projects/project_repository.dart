import '../../data/models.dart';
import '../../services/api_client.dart';

abstract interface class ProjectRepository {
  Future<List<PaintingProject>> getProjects();

  Future<List<PaintingProject>> getRecentProjects();

  Future<PaintingProject> getProject(String projectId);

  Future<PaintingProject> createProject(PaintingProject project);

  Future<PaintingProject> updateProject(PaintingProject project);

  Future<void> deleteProject(String projectId);

  Future<List<ProjectStep>> getProjectSteps(String projectId);

  Future<void> setProjectStepCompleted(
    ProjectStep step, {
    required bool isCompleted,
  });

  Future<void> setProjectStepPaints(
    ProjectStep step,
    List<CatalogPaint> paints,
  );

  Future<ProjectStep> createProjectStep({
    required String projectId,
    required String title,
    required String instructions,
  });

  Future<ProjectStep> updateProjectStep(ProjectStep step);

  Future<void> deleteProjectStep(ProjectStep step);

  Future<List<ProjectStep>> reorderProjectSteps(
    String projectId,
    List<String> orderedStepIds,
  );
}

class BackendProjectRepository implements ProjectRepository {
  const BackendProjectRepository(this._apiClient);

  final ApiClient _apiClient;

  @override
  Future<List<PaintingProject>> getProjects() async {
    final rows = await _apiClient.getListJson(
      '/api/projects',
      authenticated: true,
    );
    return rows.map(PaintingProject.fromMap).toList();
  }

  @override
  Future<List<PaintingProject>> getRecentProjects() async {
    final projects = await getProjects();
    if (projects.isEmpty) return projects;

    var featuredProjectIndex = 0;
    for (var index = 1; index < projects.length; index++) {
      final candidateTime = projects[index].lastStepCompletedAt;
      final featuredTime = projects[featuredProjectIndex].lastStepCompletedAt;
      if (candidateTime != null &&
          (featuredTime == null || candidateTime.isAfter(featuredTime))) {
        featuredProjectIndex = index;
      }
    }

    final featuredProject = projects[featuredProjectIndex];
    return [
      featuredProject,
      ...projects
          .where((project) => !identical(project, featuredProject))
          .take(2),
    ];
  }

  @override
  Future<PaintingProject> getProject(String projectId) async {
    final row = await _apiClient.getJson(
      '/api/projects/$projectId',
      authenticated: true,
    );
    return PaintingProject.fromMap(row);
  }

  @override
  Future<PaintingProject> createProject(PaintingProject project) async {
    final row = await _apiClient.postJson(
      '/api/projects',
      body: project.toCreateMap(),
      authenticated: true,
    );
    return PaintingProject.fromMap(row);
  }

  @override
  Future<PaintingProject> updateProject(PaintingProject project) async {
    final projectId = project.id;
    if (projectId == null) {
      throw ArgumentError('A project ID is required to update a project.');
    }
    final row = await _apiClient.putJson(
      '/api/projects/$projectId',
      body: project.toUpdateMap(),
      authenticated: true,
    );
    return PaintingProject.fromMap(row);
  }

  @override
  Future<void> deleteProject(String projectId) => _apiClient.deleteJson(
    '/api/projects/$projectId',
    authenticated: true,
  );

  @override
  Future<List<ProjectStep>> getProjectSteps(String projectId) async {
    final rows = await _apiClient.getListJson(
      '/api/projects/$projectId/steps',
      authenticated: true,
    );
    return rows.map(ProjectStep.fromMap).toList();
  }

  @override
  Future<void> setProjectStepCompleted(
    ProjectStep step, {
    required bool isCompleted,
  }) async {
    final stepId = _requireStepId(step, 'update completion');
    await _apiClient.putJson(
      '/api/projects/${step.projectId}/steps/$stepId/completion',
      body: {'isCompleted': isCompleted},
      authenticated: true,
    );
  }

  @override
  Future<void> setProjectStepPaints(
    ProjectStep step,
    List<CatalogPaint> paints,
  ) async {
    final stepId = _requireStepId(step, 'manage paints');
    await _apiClient.putJson(
      '/api/projects/${step.projectId}/steps/$stepId/paints',
      body: {
        'paintIds': paints.map((paint) => paint.id).toList(),
      },
      authenticated: true,
    );
  }

  @override
  Future<ProjectStep> createProjectStep({
    required String projectId,
    required String title,
    required String instructions,
  }) async {
    final row = await _apiClient.postJson(
      '/api/projects/$projectId/steps',
      body: {'title': title, 'instructions': instructions},
      authenticated: true,
    );
    return ProjectStep.fromMap(row);
  }

  @override
  Future<ProjectStep> updateProjectStep(ProjectStep step) async {
    final stepId = _requireStepId(step, 'update a step');
    final row = await _apiClient.putJson(
      '/api/projects/${step.projectId}/steps/$stepId',
      body: step.toUpdateMap(),
      authenticated: true,
    );
    return ProjectStep.fromMap(row);
  }

  @override
  Future<void> deleteProjectStep(ProjectStep step) async {
    final stepId = _requireStepId(step, 'delete a step');
    await _apiClient.deleteJson(
      '/api/projects/${step.projectId}/steps/$stepId',
      authenticated: true,
    );
  }

  @override
  Future<List<ProjectStep>> reorderProjectSteps(
    String projectId,
    List<String> orderedStepIds,
  ) async {
    final response = await _apiClient.putJson(
      '/api/projects/$projectId/steps/reorder',
      body: {'orderedStepIds': orderedStepIds},
      authenticated: true,
    );
    final rows = response['steps'];
    if (rows is! List) {
      throw const ApiException(
        message: 'The server returned an unexpected step order response.',
      );
    }
    return rows
        .whereType<Map<String, dynamic>>()
        .map(ProjectStep.fromMap)
        .toList();
  }

  String _requireStepId(ProjectStep step, String action) {
    final stepId = step.id;
    if (stepId == null) {
      throw ArgumentError('A step ID is required to $action.');
    }
    return stepId;
  }
}

String projectErrorMessage(Object error) {
  if (error is ApiException) {
    if (error.statusCode == 401) {
      return 'Your session is no longer available. Sign in again and retry.';
    }
    if (error.statusCode == 404) {
      return 'This project is unavailable or you do not have permission to view it.';
    }
    if (error.isNetworkFailure) {
      return 'Could not connect to the server. Check your connection and try again.';
    }
    return error.message;
  }
  return 'Something went wrong. Please try again.';
}

String projectDetailsErrorMessage(Object error) => projectErrorMessage(error);
