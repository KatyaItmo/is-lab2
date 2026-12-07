import { useState, useEffect, useCallback } from 'react';
import { Modal } from '../Modal';
import { PaginatedSelect, CustomSelect } from '../PaginatedSelect';
import { locationApi, enumApi } from '../../api/service';
import { useNotification } from '../../context/NotificationContext';
import '../workers/WorkerModals.css';

const MIN_AGE_YEARS = 18;
const MAX_AGE_YEARS = 100;
const MIN_HEIGHT = 50;
const MAX_HEIGHT = 250;
const PASSPORT_REGEX = /^[A-Za-z0-9-]{8,20}$/;

function toDateInputValue(dateValue) {
    if (!dateValue) return '';
    const d = new Date(dateValue);
    if (Number.isNaN(d.getTime())) return '';
    const pad = (n) => String(n).padStart(2, '0');
    return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

function getBirthdayBounds() {
    const now = new Date();
    const maxDate = new Date(now.getFullYear() - MIN_AGE_YEARS, now.getMonth(), now.getDate());
    const minDate = new Date(now.getFullYear() - MAX_AGE_YEARS, now.getMonth(), now.getDate());
    return {
        minBirthdayStr: toDateInputValue(minDate),
        maxBirthdayStr: toDateInputValue(maxDate),
        minDate,
        maxDate,
    };
}

export function PersonFormModal({ isOpen, onClose, initialPerson, onSubmit }) {
    const { showNotification } = useNotification();
    const isEditMode = Boolean(initialPerson);

    const [colorsList, setColorsList] = useState([]);
    const [countriesList, setCountriesList] = useState([]);
    const [isLoadingRefs, setIsLoadingRefs] = useState(false);

    const [eyeColor, setEyeColor] = useState('');
    const [hairColor, setHairColor] = useState('');
    const [locationId, setLocationId] = useState('');
    const [birthday, setBirthday] = useState('');
    const [height, setHeight] = useState('');
    const [passportId, setPassportId] = useState('');
    const [nationality, setNationality] = useState('');
    const [isSubmitting, setIsSubmitting] = useState(false);

    const { minBirthdayStr, maxBirthdayStr, minDate, maxDate } = getBirthdayBounds();

    const fetchLocationsPage = useCallback(
        (offset, limit) => locationApi.getAll({ offset, limit }),
        []
    );

    useEffect(() => {
        if (!isOpen) return;

        let isCancelled = false;
        setIsLoadingRefs(true);

        Promise.all([enumApi.getColors(), enumApi.getCountries()])
            .then(([colors, countries]) => {
                if (isCancelled) return;
                const safeColors = colors || [];
                const safeCountries = countries || [];

                setColorsList(safeColors);
                setCountriesList(safeCountries);

                if (initialPerson) {
                    setEyeColor(initialPerson.eyeColor || '');
                    setHairColor(initialPerson.hairColor || '');
                    setLocationId(String(initialPerson.locationId ?? ''));
                    setBirthday(toDateInputValue(initialPerson.birthday));
                    setHeight(String(initialPerson.height ?? ''));
                    setPassportId(initialPerson.passportId || '');
                    setNationality(initialPerson.nationality || '');
                } else {
                    setEyeColor(safeColors.length > 0 ? safeColors[0] : '');
                    setHairColor('');
                    setLocationId('');
                    setBirthday('2000-01-01');
                    setHeight('');
                    setPassportId('');
                    setNationality('');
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
    }, [isOpen, initialPerson, showNotification]);

    const handleSubmit = async (e) => {
        e.preventDefault();

        if (!eyeColor) {
            showNotification('eye color is required', 'error');
            return;
        }
        if (!locationId) {
            showNotification('location is required', 'error');
            return;
        }
        if (!birthday) {
            showNotification('birthday is required', 'error');
            return;
        }

        const parsedBirthday = new Date(`${birthday}T00:00:00`);
        if (Number.isNaN(parsedBirthday.getTime())) {
            showNotification('invalid birthday date', 'error');
            return;
        }
        if (parsedBirthday > maxDate || parsedBirthday < minDate) {
            showNotification(`person age must be between ${MIN_AGE_YEARS} and ${MAX_AGE_YEARS} years`, 'error');
            return;
        }

        const parsedHeight = Number(height);
        if (!Number.isInteger(parsedHeight) || parsedHeight < MIN_HEIGHT || parsedHeight > MAX_HEIGHT) {
            showNotification(`height must be an integer between ${MIN_HEIGHT} and ${MAX_HEIGHT}`, 'error');
            return;
        }

        const trimmedPassport = passportId.trim();
        if (!PASSPORT_REGEX.test(trimmedPassport)) {
            showNotification('passport id must be 8-20 latin letters, digits or hyphens', 'error');
            return;
        }

        const dto = {
            ...(isEditMode ? { id: initialPerson.id } : {}),
            eyeColor,
            hairColor: hairColor || null,
            locationId: Number(locationId),
            birthday: parsedBirthday.toISOString(),
            height: parsedHeight,
            passportId: trimmedPassport,
            nationality: nationality || null,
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
            title={isEditMode ? `edit person: #${initialPerson.id}` : 'create person'}
            maxWidth="700px"
        >
            {isLoadingRefs ? (
                <p>loading dictionaries...</p>
            ) : (
                <form className="modal-form" onSubmit={handleSubmit}>
                    <div className="form-grid-2">
                        <div className="modal-field">
                            <label>passport id (8-20 chars) *</label>
                            <input
                                type="text"
                                minLength={8}
                                maxLength={20}
                                value={passportId}
                                onChange={(e) => setPassportId(e.target.value)}
                                placeholder="4015123456"
                                required
                            />
                        </div>

                        <div className="modal-field">
                            <label>birthday (age {MIN_AGE_YEARS}-{MAX_AGE_YEARS}) *</label>
                            <input
                                type="date"
                                min={minBirthdayStr}
                                max={maxBirthdayStr}
                                value={birthday}
                                onChange={(e) => setBirthday(e.target.value)}
                                required
                            />
                        </div>

                        <div className="modal-field">
                            <label>height ({MIN_HEIGHT}-{MAX_HEIGHT} cm) *</label>
                            <input
                                type="number"
                                min={MIN_HEIGHT}
                                max={MAX_HEIGHT}
                                step="1"
                                value={height}
                                onChange={(e) => setHeight(e.target.value)}
                                placeholder="175"
                                required
                            />
                        </div>

                        <div className="modal-field">
                            <label>location *</label>
                            <PaginatedSelect
                                value={locationId}
                                onChange={setLocationId}
                                fetchPage={fetchLocationsPage}
                                formatOption={(loc) => `#${loc.id} (x: ${loc.x}, y: ${loc.y}, z: ${loc.z})`}
                                placeholder="select location"
                                autoSelectFirst={!isEditMode}
                                disabled={isSubmitting}
                            />
                        </div>

                        <div className="modal-field">
                            <label>eye color *</label>
                            <CustomSelect
                                value={eyeColor}
                                onChange={setEyeColor}
                                options={colorsList}
                                placeholder="select color"
                                disabled={isSubmitting}
                            />
                        </div>

                        <div className="modal-field">
                            <label>hair color (optional)</label>
                            <CustomSelect
                                value={hairColor}
                                onChange={setHairColor}
                                options={colorsList}
                                allowEmpty={true}
                                emptyLabel="(none)"
                                disabled={isSubmitting}
                            />
                        </div>

                        <div className="modal-field">
                            <label>nationality (optional)</label>
                            <CustomSelect
                                value={nationality}
                                onChange={setNationality}
                                options={countriesList}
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