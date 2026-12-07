import { useState, useRef, useEffect } from 'react';
import { Modal } from '../Modal';
import { importApi } from '../../api/service';
import { useNotification } from '../../context/NotificationContext';
import './ImportCsvModal.css';

const CSV_HEADER =
    'name;salary;rating;startDate;position;status;' +
    'coord_id;coord_x;coord_y;' +
    'person_id;person_eyeColor;person_hairColor;' +
    'person_loc_id;person_loc_x;person_loc_y;person_loc_z;' +
    'person_birthday;person_height;person_passportID;person_nationality;' +
    'org_id;org_annualTurnover;org_rating;org_type;' +
    'org_offAddr_id;org_offAddr_street;' +
    'org_offAddr_town_id;org_offAddr_town_x;org_offAddr_town_y;org_offAddr_town_z;' +
    'org_postAddr_id;org_postAddr_street;' +
    'org_postAddr_town_id;org_postAddr_town_x;org_postAddr_town_y;org_postAddr_town_z';

const CSV_SAMPLE_ROW =
    'Jamal;67000;6.7;2025-01-15T09:00:00+03:00;DEVELOPER;REGULAR;' +
    ';10.5;20;' +
    ';BLUE;BROWN;' +
    ';100;200;300;' +
    '1995-05-20T00:00:00+03:00;180;AB12345678;FRANCE;' +
    ';5000000;8;COMMERCIAL;' +
    ';street verity' +
    ';1;2;3;' +
    ';street jamal;' +
    ';4;5;6';

export function ImportCsvModal({ isOpen, onClose, onSuccess }) {
    const { showNotification } = useNotification();
    const fileInputRef = useRef(null);

    const [selectedFile, setSelectedFile] = useState(null);
    const [isDragging, setIsDragging] = useState(false);
    const [showFormat, setShowFormat] = useState(false);
    const [isSubmitting, setIsSubmitting] = useState(false);

    useEffect(() => {
        if (isOpen) {
            setSelectedFile(null);
            setIsDragging(false);
            setShowFormat(false);
            setIsSubmitting(false);
        }
    }, [isOpen]);

    const validateAndSetFile = (file) => {
        if (!file) return;

        if (!file.name.toLowerCase().endsWith('.csv')) {
            showNotification('only .csv files are supported', 'error');
            return;
        }
        if (file.size === 0) {
            showNotification('selected csv file is empty', 'error');
            return;
        }

        setSelectedFile(file);
    };

    const handleFileChange = (e) => {
        const file = e.target.files?.[0];
        validateAndSetFile(file);
        e.target.value = '';
    };

    const handleDrop = (e) => {
        e.preventDefault();
        setIsDragging(false);
        const file = e.dataTransfer.files?.[0];
        validateAndSetFile(file);
    };

    const handleDownloadTemplate = () => {
        const content = `${CSV_HEADER}\n${CSV_SAMPLE_ROW}\n`;
        const blob = new Blob([content], { type: 'text/csv;charset=utf-8;' });
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = 'workers_template.csv';
        link.click();
        URL.revokeObjectURL(url);
    };

    const handleSubmit = async (e) => {
        e.preventDefault();

        if (!selectedFile) {
            showNotification('please choose a .csv file first', 'error');
            return;
        }

        setIsSubmitting(true);
        try {
            const result = await importApi.uploadCsv(selectedFile);
            showNotification(`imported ${result.addedCount ?? 0} worker(s) successfully`, 'success');
            if (onSuccess) onSuccess();
            onClose();
        } catch (error) {
            showNotification(error.message || 'csv import failed', 'error');
        } finally {
            setIsSubmitting(false);
        }
    };

    return (
        <Modal isOpen={isOpen} onClose={onClose} title="import workers from csv" maxWidth="680px">
            <form className="modal-form" onSubmit={handleSubmit}>
                <input
                    ref={fileInputRef}
                    type="file"
                    accept=".csv,text/csv"
                    style={{ display: 'none' }}
                    onChange={handleFileChange}
                    disabled={isSubmitting}
                />

                <div
                    className={`import-dropzone ${isDragging ? 'dragging' : ''}`}
                    onClick={() => !isSubmitting && fileInputRef.current?.click()}
                    onDragOver={(e) => {
                        e.preventDefault();
                        if (!isSubmitting) setIsDragging(true);
                    }}
                    onDragLeave={() => setIsDragging(false)}
                    onDrop={handleDrop}
                >
                    <span className="import-dropzone-title">
                        click to select a .csv file or drag & drop it here
                    </span>
                </div>

                {selectedFile && (
                    <div className="import-file-badge">
                        <span>
                            {selectedFile.name} ({(selectedFile.size / 1024).toFixed(1)} kb)
                        </span>
                        <button
                            type="button"
                            className="import-file-clear"
                            onClick={() => setSelectedFile(null)}
                            disabled={isSubmitting}
                            title="remove file"
                        >
                            ×
                        </button>
                    </div>
                )}

                <div className="import-help-bar">
                    <button
                        type="button"
                        className="import-help-toggle"
                        onClick={() => setShowFormat((prev) => !prev)}
                        disabled={isSubmitting}
                    >
                        {showFormat ? 'hide csv format' : 'show csv format'}
                    </button>

                    <button
                        type="button"
                        className="import-template-btn"
                        onClick={handleDownloadTemplate}
                        disabled={isSubmitting}
                    >
                        download template.csv
                    </button>
                </div>

                {showFormat && (
                    <div className="import-format-box">
                        <div>
                            expected header (36 columns, semicolon-separated; leave nested id empty to create new or fill id only to reuse existing):
                        </div>
                        <code className="import-format-code">{CSV_HEADER}</code>
                    </div>
                )}

                <div className="modal-actions">
                    <button type="button" onClick={onClose} disabled={isSubmitting}>
                        cancel
                    </button>
                    <button type="submit" className="btn-primary" disabled={isSubmitting || !selectedFile}>
                        {isSubmitting ? 'importing...' : 'start import'}
                    </button>
                </div>
            </form>
        </Modal>
    );
}