import { initializeApp } from 'firebase/app';
import { getAuth, GoogleAuthProvider } from 'firebase/auth';
import { doc, getDocFromServer, getFirestore } from 'firebase/firestore';
import firebaseConfig from '../../firebase-applet-config.json';

const app = initializeApp(firebaseConfig);
export const db = getFirestore(app, firebaseConfig.firestoreDatabaseId);
export const auth = getAuth(app);
export const googleProvider = new GoogleAuthProvider();
googleProvider.setCustomParameters({ prompt: 'select_account' });

export const FIREBASE_CONSOLE_AUTH_URL = `https://console.firebase.google.com/project/${firebaseConfig.projectId}/authentication/providers`;

export enum OperationType {
  CREATE = 'create',
  UPDATE = 'update',
  DELETE = 'delete',
  LIST = 'list',
  GET = 'get',
  WRITE = 'write',
}

export interface FirestoreErrorInfo {
  error: string;
  operationType: OperationType;
  path: string | null;
  authInfo: {
    userId?: string | null;
    email?: string | null;
    emailVerified?: boolean | null;
    isAnonymous?: boolean | null;
    tenantId?: string | null;
    providerInfo?: {
      providerId?: string | null;
      email?: string | null;
    }[];
  };
}

export function handleFirestoreError(
  error: unknown,
  operationType: OperationType,
  path: string | null
): never {
  const errInfo: FirestoreErrorInfo = {
    error: error instanceof Error ? error.message : String(error),
    authInfo: {
      userId: auth.currentUser?.uid,
      email: auth.currentUser?.email,
      emailVerified: auth.currentUser?.emailVerified,
      isAnonymous: auth.currentUser?.isAnonymous,
      tenantId: auth.currentUser?.tenantId,
      providerInfo:
        auth.currentUser?.providerData?.map((provider) => ({
          providerId: provider.providerId,
          email: provider.email,
        })) || [],
    },
    operationType,
    path,
  };
  console.error('Firestore Error: ', JSON.stringify(errInfo));
  throw new Error(JSON.stringify(errInfo));
}

/**
 * Startup Firestore connectivity check (verifies config is online and valid).
 */
async function testConnection() {
  try {
    await getDocFromServer(doc(db, 'test', 'connection'));
  } catch (error) {
    if (error instanceof Error && error.message.includes('the client is offline')) {
      console.error('Please check your Firebase configuration.');
    }
  }
}

void testConnection();

// Blueprint validation constants synchronized with firebase-blueprint.json
export const FIELD_LIMITS = {
  userNameMax: 80,
  emailMax: 160,
  titleMax: 120,
  noteMax: 300,
  currencyMax: 8,
  datePattern: /^\d{4}-\d{2}-\d{2}$/,
  idPattern: /^[a-zA-Z0-9_-]+$/,
};

export function sanitizeId(raw: string): string {
  const cleaned = raw.replace(/[^a-zA-Z0-9_-]/g, '-').slice(0, 128);
  return cleaned || `doc-${Date.now()}`;
}

export function mapFirebaseAuthErrorVi(error: unknown): { message: string; needsProviderEnable?: boolean } {
  const code =
    typeof error === 'object' && error !== null && 'code' in error
      ? String((error as { code?: unknown }).code)
      : '';

  switch (code) {
    case 'auth/operation-not-allowed':
      return {
        needsProviderEnable: true,
        message:
          'Phương thức đăng nhập Email/Mật khẩu chưa được bật trong Firebase Console. Vui lòng bật tại Authentication → Sign-in method.',
      };
    case 'auth/invalid-credential':
    case 'auth/wrong-password':
    case 'auth/user-not-found':
      return { message: 'Email hoặc mật khẩu chưa chính xác.' };
    case 'auth/email-already-in-use':
      return { message: 'Email này đã được đăng ký. Vui lòng chuyển sang tab Đăng nhập.' };
    case 'auth/weak-password':
      return { message: 'Mật khẩu cần tối thiểu 6 ký tự.' };
    case 'auth/invalid-email':
      return { message: 'Địa chỉ email không hợp lệ.' };
    case 'auth/popup-closed-by-user':
      return { message: 'Bạn đã đóng cửa sổ đăng nhập Google.' };
    case 'auth/popup-blocked':
      return { message: 'Trình duyệt đang chặn cửa sổ popup Google. Hãy cho phép popup và thử lại.' };
    case 'auth/network-request-failed':
      return { message: 'Lỗi kết nối mạng. Vui lòng kiểm tra Internet và thử lại.' };
    case 'auth/too-many-requests':
      return { message: 'Thử quá nhiều lần. Vui lòng đợi ít phút rồi thử lại.' };
    default:
      return {
        message:
          error instanceof Error
            ? `Không thể xác thực: ${error.message}`
            : 'Đăng nhập thất bại. Vui lòng thử lại.',
      };
  }
}
