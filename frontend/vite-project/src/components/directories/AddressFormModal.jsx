import { useState, useEffect, useCallback } from 'react';
import { Modal } from '../Modal';
import { PaginatedSelect } from '../PaginatedSelect';
import { locationApi } from '../../api/service';
import { useNotification } from '../../context/NotificationContext';

export function AddressFormModal({ isOpen, onClose, initialAddress, onSubmit }) {
    const { showNotification } = useNotification();
    const isEditMode = Boolean(initialAddress);

    const [street, setStreet] = useState('');
    const [townId, setTownId] = useState('');
    const [isSubmitting, setIsSubmitting] = useState(false);

    useEffect(() => {
        if (!isOpen) return;

        if (initialAddress) {
            setStreet(initialAddress.street || '');
            setTownId(initialAddress.townId != null ? String(initialAddress.townId) : '');
        } else {
            setStreet('');
            setTownId('');
        }
    }, [isOpen, initialAddress]);

    const fetchLocationsPage = useCallback(
        (offset, limit) => locationApi.getAll({ offset, limit }),
        []
    );

    const handleSubmit = async (e) => {
        e.preventDefault();

        if (!street.trim()) {
            showNotification('street is required and cannot be blank', 'error');
            return;
        }

        const dto = {
            ...(isEditMode ? { id: initialAddress.id } : {}),
            street: street.trim(),
            townId: townId ? Number(townId) : null,
        };

        setIsSubmitting(true);
        try {
            await onSubmit(dto);
            onClose();
        } finally {
            setIsSubmitting(false);
        }
    };

    return (
        <Modal
            isOpen={isOpen}
            onClose={onClose}
            title={isEditMode ? `edit address: #${initialAddress.id}` : 'create address'}
            maxWidth="500px"
        >
            <form className="modal-form" onSubmit={handleSubmit}>
                <div className="modal-field">
                    <label>street *</label>
                    <input
                        type="text"
                        value={street}
                        onChange={(e) => setStreet(e.target.value)}
                        placeholder="nevsky prospekt"
                        required
                    />
                </div>

                <div className="modal-field">
                    <label>town (location, optional)</label>
                    <PaginatedSelect
                        value={townId}
                        onChange={setTownId}
                        fetchPage={fetchLocationsPage}
                        formatOption={(loc) => `#${loc.id} (x: ${loc.x}, y: ${loc.y}, z: ${loc.z})`}
                        allowEmpty={true}
                        emptyLabel="(none)"
                        disabled={isSubmitting}
                    />
                </div>

                <div className="modal-actions">
                    <button type="button" onClick={onClose} disabled={isSubmitting}>
                        cancel
                    </button>
                    <button type="submit" className="btn-primary" disabled={isSubmitting}>
                        {isSubmitting ? 'saving...' : isEditMode ? 'save changes' : 'create'}
                    </button>
                </div>
            </form>
        </Modal>
    );
}