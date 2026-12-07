import { useState, useEffect, useCallback } from 'react';
import { importApi } from '../api/service';
import { useAuth } from '../context/AuthContext';
import { useNotification } from '../context/NotificationContext';
import { ImportCsvModal } from '../components/import/ImportCsvModal';
import './DirectoriesPage.css';
import './WorkersPage.css';

function formatDateTime(val) {
    if (!val) return '—';
    try {
        return new Date(val).toLocaleString();
    } catch {
        return String(val);
    }
}

export function ImportPage({ wsEvent }) {
    const { isAdmin } = useAuth();
    const { showNotification } = useNotification();

    const [history, setHistory] = useState([]);
    const [totalCount, setTotalCount] = useState(0);
    const [page, setPage] = useState(0);
    const [size, setSize] = useState(10);
    const [isLoading, setIsLoading] = useState(false);
    const [isImportModalOpen, setIsImportModalOpen] = useState(false);

    const fetchHistory = useCallback(async () => {
        setIsLoading(true);
        try {
            const { items, totalCount: total } = await importApi.getHistory({ page, size });
            setHistory(items);
            setTotalCount(total);
        } catch (error) {
            showNotification(error.message || 'failed to load import history', 'error');
        } finally {
            setIsLoading(false);
        }
    }, [page, size, showNotification]);

    useEffect(() => {
        fetchHistory();
    }, [fetchHistory, wsEvent]);

    const handleImportSuccess = () => {
        setPage(0);
        fetchHistory();
    };

    const totalPages = Math.max(1, Math.ceil(totalCount / size));

    return (
        <div>
            <h2 className="page-title">csv import & history</h2>

            <div className="workers-toolbar">
                <div className="toolbar-group">
                    <span style={{ fontSize: '16px', color: 'var(--pink-light)' }}>
                        {isAdmin
                            ? 'all users import operations'
                            : 'your import operations'}
                    </span>
                </div>

                <div className="toolbar-group">
                    <button
                        type="button"
                        className="btn-primary"
                        onClick={() => setIsImportModalOpen(true)}
                    >
                        + import csv
                    </button>
                </div>
            </div>

            <div className="table-wrapper">
                {isLoading ? (
                    <p className="empty-table-msg">loading import history...</p>
                ) : history.length === 0 ? (
                    <p className="empty-table-msg">no import operations found</p>
                ) : (
                    <table className="data-table">
                        <thead>
                        <tr>
                            <th>operation id</th>
                            <th>status</th>
                            <th>user</th>
                            <th>added objects</th>
                            <th>created at</th>
                        </tr>
                        </thead>
                        <tbody>
                        {history.map((item) => {
                            const isSuccess = item.status === 'SUCCESS';
                            return (
                                <tr key={item.id}>
                                    <td>#{item.id}</td>
                                    <td>
                                        <span className={`status-badge ${isSuccess ? '' : 'fired'}`}>
                                            {String(item.status || '').toLowerCase()}
                                        </span>
                                    </td>
                                    <td>@{item.username}</td>
                                    <td>{isSuccess && item.addedCount != null ? item.addedCount : '—'}</td>
                                    <td>{formatDateTime(item.createdAt)}</td>
                                </tr>
                            );
                        })}
                        </tbody>
                    </table>
                )}
            </div>

            <div className="pagination-bar">
                <div className="pagination-info">
                    total operations: {totalCount} | page {page + 1} of {totalPages}
                </div>

                <div className="pagination-controls">
                    <label>
                        rows:{' '}
                        <select
                            className="page-size-select"
                            value={size}
                            onChange={(e) => {
                                setSize(Number(e.target.value));
                                setPage(0);
                            }}
                        >
                            <option value={5}>5</option>
                            <option value={10}>10</option>
                            <option value={20}>20</option>
                        </select>
                    </label>

                    <button
                        type="button"
                        disabled={page === 0}
                        onClick={() => setPage((p) => Math.max(0, p - 1))}
                    >
                        {'<- prev'}
                    </button>

                    <button
                        type="button"
                        disabled={page + 1 >= totalPages}
                        onClick={() => setPage((p) => p + 1)}
                    >
                        {'next ->'}
                    </button>
                </div>
            </div>

            <ImportCsvModal
                isOpen={isImportModalOpen}
                onClose={() => setIsImportModalOpen(false)}
                onSuccess={handleImportSuccess}
            />
        </div>
    );
}