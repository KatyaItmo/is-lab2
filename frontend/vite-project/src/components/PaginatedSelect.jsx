import { useState, useEffect, useRef, useCallback } from 'react';
import { createPortal } from 'react-dom';
import { useNotification } from '../context/NotificationContext';
import './PaginatedSelect.css';

const PAGE_SIZE = 20;

function useDropdownPosition(isOpen, triggerRef) {
    const [coords, setCoords] = useState({ top: 0, left: 0, width: 0 });

    const updatePosition = useCallback(() => {
        if (!triggerRef.current) return;
        const rect = triggerRef.current.getBoundingClientRect();
        const dropdownHeight = 160;
        const spaceBelow = window.innerHeight - rect.bottom;
        const openUpward = spaceBelow < dropdownHeight + 16 && rect.top > spaceBelow;

        setCoords({
            top: openUpward
                ? Math.max(8, rect.top - dropdownHeight - 6)
                : rect.bottom + 6,
            left: rect.left,
            width: rect.width,
        });
    }, [triggerRef]);

    useEffect(() => {
        if (!isOpen) return;
        updatePosition();
        window.addEventListener('resize', updatePosition);
        window.addEventListener('scroll', updatePosition, true);
        return () => {
            window.removeEventListener('resize', updatePosition);
            window.removeEventListener('scroll', updatePosition, true);
        };
    }, [isOpen, updatePosition]);

    return coords;
}

export function PaginatedSelect({
                                    value,
                                    onChange,
                                    fetchPage,
                                    fetchById,
                                    formatOption,
                                    placeholder = 'select option',
                                    allowEmpty = false,
                                    emptyLabel = '(none)',
                                    disabled = false,
                                    autoSelectFirst = false,
                                }) {
    const { showNotification } = useNotification();
    const triggerRef = useRef(null);
    const dropdownRef = useRef(null);

    const [isOpen, setIsOpen] = useState(false);
    const [items, setItems] = useState([]);
    const [selectedItemCache, setSelectedItemCache] = useState(null);
    const [offset, setOffset] = useState(0);
    const [hasMore, setHasMore] = useState(true);
    const [isLoading, setIsLoading] = useState(false);

    const dropdownCoords = useDropdownPosition(isOpen, triggerRef);

    const loadChunk = useCallback(
        async (nextOffset, isReset = false) => {
            setIsLoading(true);
            try {
                const chunk = (await fetchPage(nextOffset, PAGE_SIZE)) || [];
                setItems((prev) => {
                    if (isReset) return chunk;
                    const existingIds = new Set(prev.map((x) => x.id));
                    const uniqueNew = chunk.filter((x) => !existingIds.has(x.id));
                    return [...prev, ...uniqueNew];
                });
                setOffset(nextOffset + chunk.length);
                setHasMore(chunk.length === PAGE_SIZE);

                if (isReset && autoSelectFirst && (value === '' || value == null) && chunk.length > 0) {
                    onChange(String(chunk[0].id));
                }
            } catch (error) {
                showNotification(error.message || 'failed to load options', 'error');
            } finally {
                setIsLoading(false);
            }
        },
        [fetchPage, autoSelectFirst, value, onChange, showNotification]
    );

    useEffect(() => {
        setItems([]);
        setOffset(0);
        setHasMore(true);
        loadChunk(0, true);
    }, [loadChunk]);

    useEffect(() => {
        if (value === '' || value == null) {
            setSelectedItemCache(null);
            return;
        }
        const found = items.find((item) => String(item.id) === String(value));
        if (found) {
            setSelectedItemCache(found);
            return;
        }
        if (fetchById) {
            let cancelled = false;
            fetchById(Number(value))
                .then((item) => {
                    if (!cancelled && item) setSelectedItemCache(item);
                })
                .catch(() => {});
            return () => {
                cancelled = true;
            };
        }
    }, [value, items, fetchById]);

    useEffect(() => {
        if (!isOpen) return;
        const handleOutside = (e) => {
            if (
                triggerRef.current &&
                !triggerRef.current.contains(e.target) &&
                dropdownRef.current &&
                !dropdownRef.current.contains(e.target)
            ) {
                setIsOpen(false);
            }
        };
        const handleEsc = (e) => {
            if (e.key === 'Escape') setIsOpen(false);
        };
        document.addEventListener('mousedown', handleOutside);
        document.addEventListener('keydown', handleEsc);
        return () => {
            document.removeEventListener('mousedown', handleOutside);
            document.removeEventListener('keydown', handleEsc);
        };
    }, [isOpen]);

    const handleScroll = (e) => {
        const el = e.currentTarget;
        const nearBottom = el.scrollHeight - el.scrollTop - el.clientHeight < 36;
        if (nearBottom && hasMore && !isLoading) {
            loadChunk(offset, false);
        }
    };

    const hasValue = value !== '' && value != null;
    const selectedObj = hasValue
        ? items.find((item) => String(item.id) === String(value)) || selectedItemCache
        : null;

    const triggerText = hasValue
        ? selectedObj
            ? formatOption(selectedObj)
            : `#${value}`
        : allowEmpty
            ? emptyLabel
            : placeholder;

    return (
        <div className="paginated-select">
            <button
                ref={triggerRef}
                type="button"
                className={`paginated-select-trigger ${isOpen ? 'open' : ''}`}
                onClick={() => !disabled && setIsOpen((prev) => !prev)}
                disabled={disabled}
            >
                <span className={`paginated-select-value ${!hasValue && !allowEmpty ? 'placeholder' : ''}`}>
                    {triggerText}
                </span>
                <span className="paginated-select-arrow">{isOpen ? '▲' : '▼'}</span>
            </button>

            {isOpen &&
                createPortal(
                    <div
                        ref={dropdownRef}
                        className="paginated-select-dropdown"
                        style={{
                            top: `${dropdownCoords.top}px`,
                            left: `${dropdownCoords.left}px`,
                            width: `${dropdownCoords.width}px`,
                        }}
                        onScroll={handleScroll}
                    >
                        {allowEmpty && (
                            <div
                                className={`paginated-select-option ${!hasValue ? 'selected' : ''}`}
                                onClick={() => {
                                    onChange('');
                                    setIsOpen(false);
                                }}
                            >
                                {emptyLabel}
                            </div>
                        )}

                        {items.map((item) => {
                            const isSelected = String(item.id) === String(value);
                            return (
                                <div
                                    key={item.id}
                                    className={`paginated-select-option ${isSelected ? 'selected' : ''}`}
                                    onClick={() => {
                                        onChange(String(item.id));
                                        setSelectedItemCache(item);
                                        setIsOpen(false);
                                    }}
                                >
                                    {formatOption(item)}
                                </div>
                            );
                        })}

                        {isLoading && <div className="paginated-select-status">loading more...</div>}

                        {!isLoading && items.length === 0 && (
                            <div className="paginated-select-status">no options found</div>
                        )}
                    </div>,
                    document.body
                )}
        </div>
    );
}

export function CustomSelect({
                                 value,
                                 onChange,
                                 options = [],
                                 formatOption = (opt) => String(opt),
                                 placeholder = 'select option',
                                 allowEmpty = false,
                                 emptyLabel = '(none)',
                                 disabled = false,
                             }) {
    const triggerRef = useRef(null);
    const dropdownRef = useRef(null);
    const [isOpen, setIsOpen] = useState(false);

    const dropdownCoords = useDropdownPosition(isOpen, triggerRef);

    useEffect(() => {
        if (!isOpen) return;
        const handleOutside = (e) => {
            if (
                triggerRef.current &&
                !triggerRef.current.contains(e.target) &&
                dropdownRef.current &&
                !dropdownRef.current.contains(e.target)
            ) {
                setIsOpen(false);
            }
        };
        const handleEsc = (e) => {
            if (e.key === 'Escape') setIsOpen(false);
        };
        document.addEventListener('mousedown', handleOutside);
        document.addEventListener('keydown', handleEsc);
        return () => {
            document.removeEventListener('mousedown', handleOutside);
            document.removeEventListener('keydown', handleEsc);
        };
    }, [isOpen]);

    const hasValue = value !== '' && value != null;
    const triggerText = hasValue
        ? formatOption(value)
        : allowEmpty
            ? emptyLabel
            : placeholder;

    return (
        <div className="paginated-select">
            <button
                ref={triggerRef}
                type="button"
                className={`paginated-select-trigger ${isOpen ? 'open' : ''}`}
                onClick={() => !disabled && setIsOpen((prev) => !prev)}
                disabled={disabled}
            >
                <span className={`paginated-select-value ${!hasValue && !allowEmpty ? 'placeholder' : ''}`}>
                    {triggerText}
                </span>
                <span className="paginated-select-arrow">{isOpen ? '▲' : '▼'}</span>
            </button>

            {isOpen &&
                createPortal(
                    <div
                        ref={dropdownRef}
                        className="paginated-select-dropdown"
                        style={{
                            top: `${dropdownCoords.top}px`,
                            left: `${dropdownCoords.left}px`,
                            width: `${dropdownCoords.width}px`,
                        }}
                    >
                        {allowEmpty && (
                            <div
                                className={`paginated-select-option ${!hasValue ? 'selected' : ''}`}
                                onClick={() => {
                                    onChange('');
                                    setIsOpen(false);
                                }}
                            >
                                {emptyLabel}
                            </div>
                        )}

                        {options.map((opt) => {
                            const isSelected = String(opt) === String(value);
                            return (
                                <div
                                    key={String(opt)}
                                    className={`paginated-select-option ${isSelected ? 'selected' : ''}`}
                                    onClick={() => {
                                        onChange(String(opt));
                                        setIsOpen(false);
                                    }}
                                >
                                    {formatOption(opt)}
                                </div>
                            );
                        })}
                    </div>,
                    document.body
                )}
        </div>
    );
}