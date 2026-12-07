import { request } from './httpClient';

function buildQueryParams({ full, offset, limit } = {}) {
    const params = new URLSearchParams();
    if (full) {
        params.append('full', 'true');
    }
    if (offset !== undefined && offset !== null && limit !== undefined && limit !== null) {
        params.append('offset', String(offset));
        params.append('limit', String(limit));
    }
    const qs = params.toString();
    return qs ? `?${qs}` : '';
}

function createEntityApi(basePath) {
    return {
        getAll: async (pagination) => {
            const query = buildQueryParams(pagination);
            const { data } = await request(`${basePath}${query}`);
            return data;
        },

        getPaginated: async ({ offset = 0, limit = 10, full = false } = {}) => {
            const query = buildQueryParams({ full, offset, limit });
            const { data, headers } = await request(`${basePath}${query}`);
            const totalCount = Number(headers.get('total-count')) || 0;
            return {
                items: data || [],
                totalCount,
            };
        },

        getAllFull: async (pagination) => {
            const query = buildQueryParams({ full: true, ...(pagination || {}) });
            const { data } = await request(`${basePath}${query}`);
            return data;
        },

        getById: async (id) => {
            const { data } = await request(`${basePath}/${id}`);
            return data;
        },

        create: async (dto) => {
            const { data } = await request(basePath, {
                method: 'POST',
                body: JSON.stringify(dto),
            });
            return data;
        },

        update: async (dto) => {
            const { data } = await request(basePath, {
                method: 'PUT',
                body: JSON.stringify(dto),
            });
            return data;
        },

        delete: async (id) => {
            const { data } = await request(`${basePath}/${id}`, {
                method: 'DELETE',
            });
            return data;
        },

        getDependencies: async (id) => {
            const { data } = await request(`${basePath}/${id}/dependencies`);
            return data;
        },

        getExcept: async (id, pagination) => {
            const query = buildQueryParams(pagination);
            const { data } = await request(`${basePath}/except/${id}${query}`);
            return data;
        },

        reassignAndDelete: async (id, updates) => {
            const { data } = await request(`${basePath}/${id}/reassign-delete`, {
                method: 'POST',
                body: JSON.stringify(updates),
            });
            return data;
        },
    };
}

export const organizationApi = {
    ...createEntityApi('/organization'),
    getAverageRating: async () => {
        const { data } = await request('/organization/average-rating');
        return data;
    },
};

export const personApi = createEntityApi('/person');
export const addressApi = createEntityApi('/address');
export const locationApi = createEntityApi('/location');
export const coordinatesApi = createEntityApi('/coordinates');

export const workerApi = {
    getPaginated: async ({ filteredValue = '', sortOrder = 'asc', page = 0, size = 10 } = {}) => {
        const params = new URLSearchParams({
            sortOrder,
            page: String(page),
            size: String(size),
        });

        if (filteredValue && filteredValue.trim() !== '') {
            params.append('filteredValue', filteredValue.trim());
        }

        const { data, headers } = await request(`/worker?${params.toString()}`);
        const totalCount = Number(headers.get('total-count')) || 0;

        return {
            items: data || [],
            totalCount,
        };
    },

    getById: async (id) => {
        const { data } = await request(`/worker/${id}`);
        return data;
    },

    create: async (dto) => {
        const { data } = await request('/worker', {
            method: 'POST',
            body: JSON.stringify(dto),
        });
        return data;
    },

    update: async (dto) => {
        const { data } = await request('/worker', {
            method: 'PUT',
            body: JSON.stringify(dto),
        });
        return data;
    },

    delete: async (id) => {
        const { data } = await request(`/worker/${id}`, {
            method: 'DELETE',
        });
        return data;
    },

    fire: async (id) => {
        const { data } = await request(`/worker/${id}/fire`, {
            method: 'PUT',
        });
        return data;
    },

    indexSalary: async (id, coefficient) => {
        const { data } = await request(`/worker/${id}/salary?coefficient=${coefficient}`, {
            method: 'PUT',
        });
        return data;
    },

    getAverageRating: async () => {
        const { data } = await request('/worker/average-rating');
        return data;
    },

    countStatusLessThan: async (status) => {
        const { data } = await request(`/worker/count-status-less-than?status=${status}`);
        return data;
    },

    getDistinctStatuses: async () => {
        const { data } = await request('/worker/statuses');
        return data;
    },
};

export const importApi = {
    uploadCsv: async (file) => {
        const formData = new FormData();
        formData.append('file', file);

        const { data } = await request('/import', {
            method: 'POST',
            body: formData,
        });
        return data;
    },

    getHistory: async ({ page = 0, size = 10 } = {}) => {
        const params = new URLSearchParams({
            page: String(page),
            size: String(size),
        });

        const { data, headers } = await request(`/import/history?${params.toString()}`);
        const totalCount = Number(headers.get('total-count')) || 0;

        return {
            items: data || [],
            totalCount,
        };
    },
};

export const enumApi = {
    getColors: async () => {
        const { data } = await request('/enum/color');
        return data;
    },

    getCountries: async () => {
        const { data } = await request('/enum/country');
        return data;
    },

    getOrganizationTypes: async () => {
        const { data } = await request('/enum/organization_type');
        return data;
    },

    getPositions: async () => {
        const { data } = await request('/enum/position');
        return data;
    },

    getStatuses: async () => {
        const { data } = await request('/enum/status');
        return data;
    },

    getRoles: async () => {
        const { data } = await request('/enum/role');
        return data;
    },
};