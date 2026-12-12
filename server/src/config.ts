import path from 'node:path';

export const SERVER_CONFIG = {
  port: Number(process.env.PORT || 2567),
  host: process.env.HOST || '0.0.0.0',
  nodeEnv: process.env.NODE_ENV || 'development',
  firebaseProjectId: process.env.FIREBASE_PROJECT_ID || 'gen-lang-client-0485794776',
  firestoreDatabaseId:
    process.env.FIRESTORE_DATABASE_ID || 'ai-studio-android-kokborue-d96bd207-9324-40ed-942c-942ca7ba18eb',
  storageBucket: process.env.FIREBASE_STORAGE_BUCKET || 'gen-lang-client-0485794776.firebasestorage.app',
  ownerAdminEmail: (process.env.OWNER_ADMIN_EMAIL || 'nursultanbaibolotov335@gmail.com').toLowerCase(),
  assetStorageDir: path.resolve(process.cwd(), process.env.ASSET_STORAGE_DIR || './storage/assets'),
  cdnBaseUrl: process.env.CDN_BASE_URL || '',
  packageName: process.env.GOOGLE_PLAY_PACKAGE_NAME || 'com.aistudio.kokboruelite.kzbrmq',
  pcWebhookSecret: process.env.PC_PAYMENT_WEBHOOK_SECRET || '',
  // Recommended transport chunk size (8 MiB stays comfortably under Cloud Run's 32 MiB single-request HTTP limit
  // while placing ZERO artificial limit on total asset pack / APK / AAB / PC archive size).
  recommendedChunkBytes: 8 * 1024 * 1024,
  platformLimitsInfo: {
    appArtificialSizeLimit: null,
    summaryRu:
      'В коде KOKBORU ELITE нет искусственных ограничений на размер файлов. Большие 3D-модели, PBR-текстуры, APK/AAB и PC-архивы передаются частями (chunked) и через HTTP Range-поток с проверкой SHA-256.',
    realInfrastructureLimits: [
      {
        service: 'Google Cloud Run (HTTP/1.1 non-streaming request)',
        limit: '32 МБ на один HTTP-запрос',
        mitigation: 'Чанковая загрузка по 8 МБ на фрагмент + HTTP Range дозагрузка без ограничения итогового размера файла.'
      },
      {
        service: 'Firebase Storage (Тариф Spark vs Blaze)',
        limit: 'Spark: 5 ГБ хранения, 1 ГБ/день скачивания; Blaze: оплата за ГБ/месяц (около $0.026/ГБ хранилища и $0.12/ГБ исходящего трафика по тарифам GCP/Firebase)',
        mitigation: 'Дифференциальное обновление по SHA-256 манифесту и CDN-кэширование исключают повторную загрузку неизменённых файлов.'
      },
      {
        service: 'Cloud Firestore',
        limit: '1 МБ на один документ',
        mitigation: 'В Firestore хранятся только лёгкие метаданные и SHA-256 чанков, сами бинарные файлы хранятся в Firebase Storage / CDN / объектном хранилище.'
      }
    ]
  }
};
