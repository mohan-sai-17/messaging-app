import React, { createContext, useContext, useState, useEffect } from 'react';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);

  // Restore session from localStorage on page reload
  useEffect(() => {
    const token      = localStorage.getItem('token');
    const username   = localStorage.getItem('username');
    const userId     = localStorage.getItem('userId');
    const privateKey = localStorage.getItem('privateKey');

    if (token && username) {
      setUser({ token, username, userId: Number(userId), privateKey });
    }
  }, []);

  /**
   * Persists auth data and private key to localStorage.
   * The private key is essential for decrypting messages (E2E).
   */
  const login = ({ token, username, userId, privateKey }) => {
    localStorage.setItem('token',      token);
    localStorage.setItem('username',   username);
    localStorage.setItem('userId',     userId);
    localStorage.setItem('privateKey', privateKey);
    setUser({ token, username, userId, privateKey });
  };

  const logout = () => {
    localStorage.clear();
    setUser(null);
  };

  return (
    <AuthContext.Provider value={{ user, login, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
