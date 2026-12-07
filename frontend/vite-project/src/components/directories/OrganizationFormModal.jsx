import { useState, useEffect, useCallback } from 'react';
import { Modal } from '../Modal';
import { PaginatedSelect, CustomSelect } from '../PaginatedSelect';
import { addressApi, enumApi } from '../../api/service';
import { useNotification } from '../../context/NotificationContext';
import '../workers/WorkerModals.css';

const MIN_TURNOVER = 100000;
const MAX_TURNOVER = 100000000000;
const MIN_RATING = 1;
const MAX_RATING = 10;

export function OrganizationFormModal({ isOpen, onClose, initialOrganization, onSubmit }) {
    const { showNotification } = useNotification();
    const isEditMode = Boolean(initialOrganization);

    const [typesList, setTypesList] = useState([]);
    const [isLoadingRefs, setIsLoadingRefs] = useState(false);

    const [officialAddressId, setOfficialAddressId] = useState('');
    const [annualTurnover, setAnnualTurnover] = useState('');
    const [rating, setRating] = useState('');
    const [type, setType] = useState('');
    const [postalAddressId, setPostalAddressId] = useState('');
    const [isSubmitting, setIsSubmitting] = useState(false);

    const fetchAddressesPage = useCallback(
        (offset, limit) => addressApi.getAll({ offset, limit }),
        []
    );

    useEffect(() => {
        if (!isOpen) return;

        let isCancelled = false;
        setIsLoadingRefs(true);

        enumApi.getOrganizationTypes()
            .then((orgTypes) => {
                if (isCancelled) return;
                setTypesList(orgTypes || []);

                if (initialOrganization) {
                    setOfficialAddressId(
                        initialOrganization.officialAddressId != null
                            ? String(initialOrganization.officialAddressId)
                            : ''
                    );
                    setAnnualTurnover(String(initialOrganization.annualTurnover ?? ''));
                    setRating(String(initialOrganization.rating ?? ''));
                    setType(initialOrganization.type || '');
                    setPostalAddressId(String(initialOrganization.postalAddressId ?? ''));
                } else {
                    setOfficialAddressId('');
                    setAnnualTurnover('');
                    setRating('');
                    setType('');
                    setPostalAddressId('');
                }
            })
            .catch((error) => {
                if (!isCancelled) {
                    showNotification(error.message || 'failed to load organization types', 'error');
                }
            })
            .finally(() => {
                if (!isCancelled) setIsLoadingRefs(false);
            });

        return () => {
            isCancelled = true;
        };
    }, [isOpen, initialOrganization, showNotification]);

    const handleSubmit = async (e) => {
        e.preventDefault();

        const parsedTurnover = Number(annualTurnover);
        if (!Number.isInteger(parsedTurnover) || parsedTurnover < MIN_TURNOVER || parsedTurnover > MAX_TURNOVER) {
            showNotification(`annual turnover must be an integer between ${MIN_TURNOVER} and ${MAX_TURNOVER}`, 'error');
            return;
        }

        const parsedRating = Number(rating);
        if (!Number.isInteger(parsedRating) || parsedRating < MIN_RATING || parsedRating > MAX_RATING) {
            showNotification(`rating must be an integer between ${MIN_RATING} and ${MAX_RATING}`, 'error');
            return;
        }

        if (!postalAddressId) {
            showNotification('postal address is required', 'error');
            return;
        }

        const dto = {
            ...(isEditMode
                ? {
                    id: initialOrganization.id,
                    employeesCount: initialOrganization.employeesCount ?? null,
                }
                : { employeesCount: null }),
            officialAddressId: officialAddressId ? Number(officialAddressId) : null,
            annualTurnover: parsedTurnover,
            rating: parsedRating,
            type: type || null,
            postalAddressId: Number(postalAddressId),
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
            title={isEditMode ? `edit organization: #${initialOrganization.id}` : 'create organization'}
            maxWidth="960px"
        >
            {isLoadingRefs ? (
                <p>loading dictionaries...</p>
            ) : (
                <form className="modal-form" onSubmit={handleSubmit}>
                    <div className="form-grid-2">
                        <div className="modal-field">
                            <label>annual turnover (100000 - 100000000000) *</label>
                            <input
                                type="number"
                                min={MIN_TURNOVER}
                                max={MAX_TURNOVER}
                                step="1"
                                value={annualTurnover}
                                onChange={(e) => setAnnualTurnover(e.target.value)}
                                placeholder="5000000"
                                required
                            />
                        </div>

                        <div className="modal-field">
                            <label>rating (1 - 10) *</label>
                            <input
                                type="number"
                                min={MIN_RATING}
                                max={MAX_RATING}
                                step="1"
                                value={rating}
                                onChange={(e) => setRating(e.target.value)}
                                placeholder="8"
                                required
                            />
                        </div>

                        <div className="modal-field">
                            <label>postal address *</label>
                            <PaginatedSelect
                                value={postalAddressId}
                                onChange={setPostalAddressId}
                                fetchPage={fetchAddressesPage}
                                formatOption={(addr) => `#${addr.id} (${addr.street})`}
                                placeholder="select postal address"
                                autoSelectFirst={!isEditMode}
                                disabled={isSubmitting}
                            />
                        </div>

                        <div className="modal-field">
                            <label>official address (optional)</label>
                            <PaginatedSelect
                                value={officialAddressId}
                                onChange={setOfficialAddressId}
                                fetchPage={fetchAddressesPage}
                                formatOption={(addr) => `#${addr.id} (${addr.street})`}
                                allowEmpty={true}
                                emptyLabel="(none)"
                                disabled={isSubmitting}
                            />
                        </div>

                        <div className="modal-field">
                            <label>organization type (optional)</label>
                            <CustomSelect
                                value={type}
                                onChange={setType}
                                options={typesList}
                                allowEmpty={true}
                                emptyLabel="(none)"
                                disabled={isSubmitting}
                            />
                        </div>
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
            )}
        </Modal>
    );
}