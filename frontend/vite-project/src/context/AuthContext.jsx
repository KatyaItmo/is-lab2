import { createContext, useContext, useState, useEffect, useCallback } from 'react';
import { request, setUnauthorizedHandler } from '../api/httpClient';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
    const [token, setToken] = useState(() => localStorage.getItem('token'));
    const [username, setUsername] = useState(() => localStorage.getItem('username'));
    const [role, setRole] = useState(() => localStorage.getItem('role') || 'USER');

    const clearAuth = useCallback(() => {
        localStorage.removeItem('token');
        localStorage.removeItem('username');
        localStorage.removeItem('role');
        setToken(null);
        setUsername(null);
        setRole('USER');
    }, []);

    useEffect(() => {
        setUnauthorizedHandler(clearAuth);
    }, [clearAuth]);

    const login = async (loginUsername, password) => {
        const { data } = await request('/auth/login', {
            method: 'POST',
            body: JSON.stringify({ username: loginUsername, password }),
        });

        const userRole = data.role || 'USER';
        localStorage.setItem('token', data.token);
        localStorage.setItem('username', data.username);
        localStorage.setItem('role', userRole);
        setToken(data.token);
        setUsername(data.username);
        setRole(userRole);
    };

    const register = async (regUsername, password, regRole = 'USER', adminSecret = '') => {
        const { data } = await request('/auth/register', {
            method: 'POST',
            body: JSON.stringify({
                username: regUsername,
                password,
                role: regRole,
                adminSecret: regRole === 'ADMIN' ? adminSecret : null,
            }),
        });

        const userRole = data.role || regRole || 'USER';
        localStorage.setItem('token', data.token);
        localStorage.setItem('username', data.username);
        localStorage.setItem('role', userRole);
        setToken(data.token);
        setUsername(data.username);
        setRole(userRole);
    };

    const logout = async () => {
        try {
            await request('/auth/logout', { method: 'POST' });
        } catch {
        } finally {
            clearAuth();
        }
    };

    const isAuthenticated = Boolean(token);
    const isAdmin = role === 'ADMIN';

    return (
        <AuthContext.Provider value={{ token, username, role, isAdmin, isAuthenticated, login, register, logout }}>
            {children}
        </AuthContext.Provider>
    );
}

export function useAuth() {
    const context = useContext(AuthContext);
    if (!context) {
        throw new Error('useAuth must be used inside AuthProvider');
    }
    return context;
}