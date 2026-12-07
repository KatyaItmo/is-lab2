import { useState, useEffect, useCallback } from 'react';
import { Modal } from '../Modal';
import { PaginatedSelect, CustomSelect } from '../PaginatedSelect';
import {
    coordinatesApi,
    organizationApi,
    personApi,
    enumApi,
} from '../../api/service';
import { useNotification } from '../../context/NotificationContext';
import './WorkerModals.css';

const MIN_SALARY = 10000;
const MAX_SALARY = 10000000;
const MAX_RATING = 10;

function toDateTimeLocal(dateValue) {
    if (!dateValue) return '';
    const d = new Date(dateValue);
    if (Number.isNaN(d.getTime())) return '';
    const pad = (n) => String(n).padStart(2, '0');
    return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

export function WorkerFormModal({ isOpen, onClose, initialWorker, onSubmit }) {
    const { showNotification } = useNotification();
    const isEditMode = Boolean(initialWorker);

    const [positionsList, setPositionsList] = useState([]);
    const [statusesList, setStatusesList] = useState([]);
    const [isLoadingRefs, setIsLoadingRefs] = useState(false);

    const [name, setName] = useState('');
    const [coordinatesId, setCoordinatesId] = useState('');
    const [organizationId, setOrganizationId] = useState('');
    const [salary, setSalary] = useState('');
    const [rating, setRating] = useState('');
    const [startDate, setStartDate] = useState('');
    const [position, setPosition] = useState('');
    const [status, setStatus] = useState('REGULAR');
    const [personId, setPersonId] = useState('');
    const [isSubmitting, setIsSubmitting] = useState(false);

    const fetchCoordinatesPage = useCallback(
        (offset, limit) => coordinatesApi.getAll({ offset, limit }),
        []
    );

    const fetchOrganizationsPage = useCallback(
        (offset, limit) => organizationApi.getAll({ offset, limit }),
        []
    );

    const fetchPersonsPage = useCallback(
        (offset, limit) => personApi.getAll({ offset, limit }),
        []
    );

    useEffect(() => {
        if (!isOpen) return;

        let isCancelled = false;
        setIsLoadingRefs(true);

        Promise.all([enumApi.getPositions(), enumApi.getStatuses()])
            .then(([positions, statuses]) => {
                if (isCancelled) return;
                const safePositions = positions || [];
                const allowedStatuses = (statuses || []).filter((s) => s !== 'FIRED');

                setPositionsList(safePositions);
                setStatusesList(allowedStatuses);

                if (initialWorker) {
                    setName(initialWorker.name || '');
                    setCoordinatesId(String(initialWorker.coordinatesId ?? ''));
                    setOrganizationId(
                        initialWorker.organizationId != null
                            ? String(initialWorker.organizationId)
                            : ''
                    );
                    setSalary(String(initialWorker.salary ?? ''));
                    setRating(String(initialWorker.rating ?? ''));
                    setStartDate(toDateTimeLocal(initialWorker.startDate));
                    setPosition(initialWorker.position || '');
                    setStatus(
                        initialWorker.status && initialWorker.status !== 'FIRED'
                            ? initialWorker.status
                            : allowedStatuses[0] || 'REGULAR'
                    );
                    setPersonId(String(initialWorker.personId ?? ''));
                } else {
                    setName('');
                    setCoordinatesId('');
                    setOrganizationId('');
                    setSalary('');
                    setRating('');
                    setStartDate(toDateTimeLocal(new Date()));
                    setPosition('');
                    setStatus(allowedStatuses[0] || 'REGULAR');
                    setPersonId('');
                }
            })
            .catch((error) => {
                if (!isCancelled) {
                    showNotification(error.message || 'failed to load dictionaries', 'error');
                }
            })
            .finally(() => {
                if (!isCancelled) setIsLoadingRefs(false);
            });

        return () => {
            isCancelled = true;
        };
    }, [isOpen, initialWorker, showNotification]);

    const handleSubmit = async (e) => {
        e.preventDefault();

        if (!name.trim()) {
            showNotification('name is required and cannot be blank', 'error');
            return;
        }
        if (!coordinatesId || !organizationId || !personId) {
            showNotification('coordinates, organization and person are required', 'error');
            return;
        }

        const parsedSalary = Number(salary);
        if (!Number.isInteger(parsedSalary) || parsedSalary < MIN_SALARY || parsedSalary > MAX_SALARY) {
            showNotification(`salary must be an integer between ${MIN_SALARY} and ${MAX_SALARY}`, 'error');
            return;
        }

        const parsedRating = Number(rating);
        if (Number.isNaN(parsedRating) || !Number.isFinite(parsedRating) || parsedRating <= 0 || parsedRating > MAX_RATING) {
            showNotification(`rating must be greater than 0 and <= ${MAX_RATING}`, 'error');
            return;
        }

        if (!startDate) {
            showNotification('start date is required', 'error');
            return;
        }
        const parsedStartDate = new Date(startDate);
        if (Number.isNaN(parsedStartDate.getTime())) {
            showNotification('invalid start date format', 'error');
            return;
        }

        if (!status || status === 'FIRED') {
            showNotification('valid active status is required', 'error');
            return;
        }

        const dto = {
            ...(isEditMode
                ? { id: initialWorker.id, creationTime: initialWorker.creationTime }
                : {}),
            name: name.trim(),
            coordinatesId: Number(coordinatesId),
            organizationId: Number(organizationId),
            salary: parsedSalary,
            rating: parsedRating,
            startDate: parsedStartDate.toISOString(),
            position: position || null,
            status,
            personId: Number(personId),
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
            title={isEditMode ? `edit worker: #${initialWorker.id}` : 'create new worker'}
            maxWidth="720px"
        >
            {isLoadingRefs ? (
                <p>loading dictionaries...</p>
            ) : (
                <form className="modal-form" onSubmit={handleSubmit}>
                    <div className="form-grid-2">
                        <div className="modal-field">
                            <label>name *</label>
                            <input
                                type="text"
                                value={name}
                                onChange={(e) => setName(e.target.value)}
                                placeholder="worker name"
                                required
                            />
                        </div>

                        <div className="modal-field">
                            <label>start date *</label>
                            <input
                                type="datetime-local"
                                value={startDate}
                                onChange={(e) => setStartDate(e.target.value)}
                                required
                            />
                        </div>

                        <div className="modal-field">
                            <label>salary ({MIN_SALARY} - {MAX_SALARY}) *</label>
                            <input
                                type="number"
                                min={MIN_SALARY}
                                max={MAX_SALARY}
                                step="1"
                                value={salary}
                                onChange={(e) => setSalary(e.target.value)}
                                placeholder="100000"
                                required
                            />
                        </div>

                        <div className="modal-field">
                            <label>rating ({">"} 0 and {"<="} {MAX_RATING}) *</label>
                            <input
                                type="number"
                                step="any"
                                min="0.01"
                                max={MAX_RATING}
                                value={rating}
                                onChange={(e) => setRating(e.target.value)}
                                placeholder="4.8"
                                required
                            />
                        </div>

                        <div className="modal-field">
                            <label>coordinates *</label>
                            <PaginatedSelect
                                value={coordinatesId}
                                onChange={setCoordinatesId}
                                fetchPage={fetchCoordinatesPage}
                                formatOption={(c) => `#${c.id} (x: ${c.x}, y: ${c.y})`}
                                placeholder="select coordinates"
                                autoSelectFirst={!isEditMode}
                                disabled={isSubmitting}
                            />
                        </div>

                        <div className="modal-field">
                            <label>organization *</label>
                            <PaginatedSelect
                                value={organizationId}
                                onChange={setOrganizationId}
                                fetchPage={fetchOrganizationsPage}
                                fetchById={organizationApi.getById}
                                formatOption={(org) => `#${org.id} (${org.type || 'NO_TYPE'}, turnover: ${org.annualTurnover})`}
                                placeholder="select organization"
                                autoSelectFirst={!isEditMode}
                                disabled={isSubmitting}
                            />
                        </div>

                        <div className="modal-field">
                            <label>person *</label>
                            <PaginatedSelect
                                value={personId}
                                onChange={setPersonId}
                                fetchPage={fetchPersonsPage}
                                fetchById={personApi.getById}
                                formatOption={(p) => `#${p.id} (passport: ${p.passportId})`}
                                placeholder="select person"
                                autoSelectFirst={!isEditMode}
                                disabled={isSubmitting}
                            />
                        </div>

                        <div className="modal-field">
                            <label>status *</label>
                            <CustomSelect
                                value={status}
                                onChange={setStatus}
                                options={statusesList}
                                placeholder="select status"
                                disabled={isSubmitting}
                            />
                        </div>

                        <div className="modal-field">
                            <label>position (optional)</label>
                            <CustomSelect
                                value={position}
                                onChange={setPosition}
                                options={positionsList}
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