import { useState, useEffect } from 'react';
import { useAuth } from '../context/AuthContext';
import { useNotification } from '../context/NotificationContext';
import { enumApi } from '../api/service';
import './AuthPage.css';

export function AuthPage() {
    const { login, register } = useAuth();
    const { showNotification } = useNotification();

    const [isRegisterMode, setIsRegisterMode] = useState(false);
    const [username, setUsername] = useState('');
    const [password, setPassword] = useState('');
    const [role, setRole] = useState('USER');
    const [adminSecret, setAdminSecret] = useState('');
    const [availableRoles, setAvailableRoles] = useState(['USER', 'ADMIN']);
    const [isSubmitting, setIsSubmitting] = useState(false);

    useEffect(() => {
        if (!isRegisterMode) return;

        let isMounted = true;
        enumApi.getRoles()
            .then((roles) => {
                if (isMounted && Array.isArray(roles) && roles.length > 0) {
                    setAvailableRoles(roles);
                }
            })
            .catch(() => {
            });

        return () => {
            isMounted = false;
        };
    }, [isRegisterMode]);

    const handleSubmit = async (e) => {
        e.preventDefault();

        if (!username.trim() || !password.trim()) {
            showNotification('username and password cannot be empty', 'error');
            return;
        }

        if (isRegisterMode && role === 'ADMIN' && !adminSecret.trim()) {
            showNotification('admin secret code is required', 'error');
            return;
        }

        setIsSubmitting(true);
        try {
            if (isRegisterMode) {
                await register(username, password, role, adminSecret);
                showNotification(`welcome, @${username.trim()} (${role.toLowerCase()})!`, 'success');
            } else {
                await login(username, password);
                showNotification(`logged in as @${username.trim()}`, 'success');
            }
        } catch (error) {
            showNotification(error.message || 'authentication failed', 'error');
        } finally {
            setIsSubmitting(false);
        }
    };

    const toggleMode = () => {
        setIsRegisterMode((prev) => !prev);
        setPassword('');
        setRole('USER');
        setAdminSecret('');
    };

    const handleRoleChange = (e) => {
        const selectedRole = e.target.value;
        setRole(selectedRole);
        if (selectedRole !== 'ADMIN') {
            setAdminSecret('');
        }
    };

    return (
        <div className="auth-wrapper">
            <div className="auth-card">
                <h2 className="auth-title">{isRegisterMode ? 'register' : 'login'}</h2>

                <form className="auth-form" onSubmit={handleSubmit}>
                    <div className="auth-field">
                        <label htmlFor="username">username</label>
                        <input
                            id="username"
                            type="text"
                            placeholder="enter username"
                            value={username}
                            onChange={(e) => setUsername(e.target.value)}
                            disabled={isSubmitting}
                            autoComplete="username"
                        />
                    </div>

                    <div className="auth-field">
                        <label htmlFor="password">password</label>
                        <input
                            id="password"
                            type="password"
                            placeholder="enter password"
                            value={password}
                            onChange={(e) => setPassword(e.target.value)}
                            disabled={isSubmitting}
                            autoComplete={isRegisterMode ? 'new-password' : 'current-password'}
                        />
                    </div>

                    {isRegisterMode && (
                        <div className="auth-field">
                            <label htmlFor="role">role</label>
                            <select
                                id="role"
                                value={role}
                                onChange={handleRoleChange}
                                disabled={isSubmitting}
                            >
                                {availableRoles.map((r) => (
                                    <option key={r} value={r}>
                                        {r.toLowerCase()}
                                    </option>
                                ))}
                            </select>
                        </div>
                    )}

                    {isRegisterMode && role === 'ADMIN' && (
                        <div className="auth-field">
                            <label htmlFor="adminSecret">admin secret code</label>
                            <input
                                id="adminSecret"
                                type="password"
                                placeholder="enter secret code"
                                value={adminSecret}
                                onChange={(e) => setAdminSecret(e.target.value)}
                                disabled={isSubmitting}
                                autoComplete="off"
                            />
                        </div>
                    )}

                    <button type="submit" className="auth-submit-btn" disabled={isSubmitting}>
                        {isSubmitting ? 'please wait...' : isRegisterMode ? 'register' : 'login'}
                    </button>
                </form>

                <div className="auth-switch">
                    <button type="button" className="auth-switch-link" onClick={toggleMode} disabled={isSubmitting}>
                        {isRegisterMode ? 'already have an account? login' : 'no account? register'}
                    </button>
                </div>
            </div>
        </div>
    );
}