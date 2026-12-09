import 'package:flutter/material.dart';

import '../services/api_client.dart';
import 'app_theme.dart';
import '../data/models.dart';
import '../features/home/home_screen.dart';
import '../features/paints/paints_screen.dart';
import '../features/profile/profile_screen.dart';
import '../features/paints/paint_repository.dart';
import '../features/projects/project_details_screen.dart';
import '../features/projects/project_photo_repository.dart';
import '../features/projects/project_repository.dart';
import '../features/projects/projects_screen.dart';
import '../features/schemes/painting_scheme_repository.dart';
import '../features/schemes/painting_schemes_screen.dart';

class AppNavigation extends StatefulWidget {
  const AppNavigation({
    super.key,
    required this.email,
    required this.onLogout,
    required this.paintRepository,
    required this.projectRepository,
    this.apiClient,
    this.photoRepository,
    this.schemeRepository,
    this.schemePreviewPicker,
    this.selectedTheme = PaintbenchTheme.darkGold,
    this.onThemeChanged,
  });

  final String email;
  final Future<void> Function() onLogout;
  final PaintRepository paintRepository;
  final ProjectRepository projectRepository;
  final ApiClient? apiClient;
  final ProjectPhotoRepository? photoRepository;
  final PaintingSchemeRepository? schemeRepository;
  final SchemePreviewPicker? schemePreviewPicker;
  final PaintbenchTheme selectedTheme;
  final Future<void> Function(PaintbenchTheme theme)? onThemeChanged;

  @override
  State<AppNavigation> createState() => _AppNavigationState();
}

class _AppNavigationState extends State<AppNavigation> {
  int _selectedIndex = 0;
  late final ProjectRepository _projectRepository;
  late final PaintRepository _paintRepository;
  late final ProjectPhotoRepository _photoRepository;
  final _homeKey = GlobalKey<HomeScreenState>();
  final _projectsKey = GlobalKey<ProjectsScreenState>();
  final _profileKey = GlobalKey<ProfileScreenState>();
  late final PaintingSchemeRepository _schemeRepository;
  late final SchemePreviewPicker _schemePreviewPicker;

  @override
  void initState() {
    super.initState();
    _projectRepository = widget.projectRepository;
    _paintRepository = widget.paintRepository;
    final apiClient = widget.apiClient;
    _photoRepository =
        widget.photoRepository ??
        (apiClient == null
            ? throw StateError('The project photo API is required.')
            : BackendProjectPhotoRepository(apiClient));
    _schemeRepository =
        widget.schemeRepository ??
        (apiClient != null
            ? BackendPaintingSchemeRepository(
                apiClient,
                paintRepository: _paintRepository,
              )
            : throw StateError(
                'The painting scheme API is required.',
              ));
    _schemePreviewPicker =
        widget.schemePreviewPicker ?? DeviceSchemePreviewPicker();
  }

  void _selectTab(int index) {
    setState(() => _selectedIndex = index);
    if (index == 4) _profileKey.currentState?.loadStats();
  }

  void _openCreateProject() {
    _selectTab(1);
    WidgetsBinding.instance.addPostFrameCallback((_) {
      _projectsKey.currentState?.openCreateProject();
    });
  }

  Future<void> _openProjectDetails(PaintingProject project) async {
    await Navigator.of(context).push<void>(
      MaterialPageRoute<void>(
        builder: (_) => ProjectDetailsScreen(
          project: project,
          repository: _projectRepository,
          paintRepository: _paintRepository,
          photoRepository: _photoRepository,
        ),
      ),
    );
    if (mounted) await _homeKey.currentState?.loadRecentProjects();
  }

  @override
  Widget build(BuildContext context) {
    final screens = [
      HomeScreen(
        key: _homeKey,
        onNavigate: _selectTab,
        onCreateProject: _openCreateProject,
        onOpenProject: _openProjectDetails,
        projectRepository: _projectRepository,
        photoRepository: _photoRepository,
      ),
      ProjectsScreen(
        key: _projectsKey,
        repository: _projectRepository,
        paintRepository: _paintRepository,
        photoRepository: _photoRepository,
        schemeRepository: _schemeRepository,
      ),
      PaintsScreen(repository: _paintRepository),
      PaintingSchemesScreen(
        repository: _schemeRepository,
        paintRepository: _paintRepository,
        previewPicker: _schemePreviewPicker,
      ),
      ProfileScreen(
        key: _profileKey,
        email: widget.email,
        projectRepository: _projectRepository,
        paintRepository: _paintRepository,
        onLogout: widget.onLogout,
        selectedTheme: widget.selectedTheme,
        onThemeChanged: widget.onThemeChanged ?? (_) async {},
      ),
    ];

    return Scaffold(
      body: IndexedStack(index: _selectedIndex, children: screens),
      bottomNavigationBar: NavigationBar(
        selectedIndex: _selectedIndex,
        onDestinationSelected: _selectTab,
        destinations: const [
          NavigationDestination(
            icon: Icon(Icons.home_outlined, size: 24),
            selectedIcon: Icon(Icons.home, size: 25),
            label: 'Home',
          ),
          NavigationDestination(
            icon: Icon(Icons.view_kanban_outlined, size: 24),
            selectedIcon: Icon(Icons.view_kanban, size: 25),
            label: 'Projects',
          ),
          NavigationDestination(
            icon: Icon(Icons.palette_outlined, size: 24),
            selectedIcon: Icon(Icons.palette, size: 25),
            label: 'Paints',
          ),
          NavigationDestination(
            icon: Icon(Icons.auto_awesome_outlined, size: 24),
            selectedIcon: Icon(Icons.auto_awesome, size: 25),
            label: 'Schemes',
          ),
          NavigationDestination(
            icon: Icon(Icons.person_outline, size: 24),
            selectedIcon: Icon(Icons.person, size: 25),
            label: 'Profile',
          ),
        ],
      ),
    );
  }
}
