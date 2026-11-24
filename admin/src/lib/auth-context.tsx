'use client';

import React, {
  createContext,
  useContext,
  useEffect,
  useState,
  useCallback,
  type ReactNode,
} from 'react';
import {
  auth,
  onAuthStateChanged,
  signOut as firebaseSignOut,
  getIdToken,
  type User,
} from '@/lib/firebase';

interface AuthContextValue {
  currentUser: User | null;
  idToken: string | null;
  loading: boolean;
  signOut: () => Promise<void>;
  refreshToken: () => Promise<string | null>;
}

const AuthContext = createContext<AuthContextValue>({
  currentUser: null,
  idToken: null,
  loading: true,
  signOut: async () => {},
  refreshToken: async () => null,
});

export function AuthProvider({ children }: { children: ReactNode }) {
  const [currentUser, setCurrentUser] = useState<User | null>(null);
  const [idToken, setIdToken] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  const refreshToken = useCallback(async (): Promise<string | null> => {
    const token = await getIdToken();
    setIdToken(token);
    return token;
  }, []);

  useEffect(() => {
    const unsubscribe = onAuthStateChanged(auth, async (user) => {
      setCurrentUser(user);
      if (user) {
        const token = await getIdToken();
        setIdToken(token);
        if (typeof document !== 'undefined') {
          document.cookie = 'pv_session=active; path=/; max-age=86400; SameSite=Lax';
        }

        // Refresh token every 50 minutes (Firebase tokens expire after 60 min)
        const interval = setInterval(async () => {
          const refreshed = await getIdToken();
          setIdToken(refreshed);
        }, 50 * 60 * 1000);

        setLoading(false);
        return () => clearInterval(interval);
      } else {
        setIdToken(null);
        if (typeof document !== 'undefined') {
          document.cookie = 'pv_session=; path=/; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/; SameSite=Lax';
        }
        setLoading(false);
      }
    });

    return unsubscribe;
  }, []);

  const signOut = useCallback(async () => {
    await firebaseSignOut();
    setCurrentUser(null);
    setIdToken(null);
    if (typeof document !== 'undefined') {
      document.cookie = 'pv_session=; path=/; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/; SameSite=Lax';
    }
  }, []);

  return (
    <AuthContext.Provider value={{ currentUser, idToken, loading, signOut, refreshToken }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  return useContext(AuthContext);
}
