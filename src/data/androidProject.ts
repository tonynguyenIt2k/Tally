import { ANDROID_CORE_FILES, type AndroidSourceFile } from './androidProjectCore';
import { ANDROID_UI_AND_TEST_FILES } from './androidProjectUiAndTests';
import { ANDROID_CI_FILES } from './androidProjectCi';

export type { AndroidSourceFile };

export const ANDROID_PROJECT_FILES: AndroidSourceFile[] = [
  ...ANDROID_CORE_FILES,
  ...ANDROID_UI_AND_TEST_FILES,
  ...ANDROID_CI_FILES,
];

export const ARCHITECTURE_LAYERS = [
  {
    name: 'Presentation (Compose + MVVM)',
    items: ['CalendarScreen', 'CalendarViewModel (StateFlow)', 'MoniiNavGraph', 'Material Design 3 Theme'],
    role: 'Renders UI reactively from immutable UiState and delegates user actions to ViewModel.',
  },
  {
    name: 'Domain (Pure Kotlin)',
    items: ['Transaction / Bill / MonthlySummary', 'Repository Interfaces', 'GetMonthlySummaryUseCase'],
    role: 'Holds business rules with zero Android, Room, or Retrofit dependencies.',
  },
  {
    name: 'Data (Offline-First)',
    items: ['Room Database & DAOs', 'Retrofit MoniiApiService', 'Entity/DTO Mappers', 'Repository Implementations'],
    role: 'Writes locally to Room immediately and synchronizes pending rows via Retrofit.',
  },
  {
    name: 'DI & Testing (Hilt + MockK)',
    items: ['DatabaseModule / NetworkModule', 'RepositoryModule (@Binds)', 'IoDispatcher Qualifier', 'MockK + Turbine Tests'],
    role: 'Inverts dependencies for clean swapping, predictable coroutines, and fast unit tests.',
  },
];

export const SOLID_PRINCIPLES = [
  { letter: 'S', title: 'Single Responsibility', detail: 'Each UseCase, Mapper, DAO, and ViewModel handles exactly one cohesive task.' },
  { letter: 'O', title: 'Open / Closed', detail: 'New categories, screens, or remote sources extend interfaces without editing core aggregation.' },
  { letter: 'L', title: 'Liskov Substitution', detail: 'Fake or MockK repositories satisfy the exact same Flow/suspend contracts as Room+Retrofit.' },
  { letter: 'I', title: 'Interface Segregation', detail: 'Split into TransactionRepository, BillRepository, and SettingsRepository instead of one god interface.' },
  { letter: 'D', title: 'Dependency Inversion', detail: 'UseCases depend only on domain interfaces; Hilt binds concrete implementations in di/Modules.kt.' },
];
