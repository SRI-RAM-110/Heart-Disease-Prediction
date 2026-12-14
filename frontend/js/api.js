/**
 * Centralized API Client for Heart Disease Prediction
 */
const API_BASE = '/api';

class ApiClient {
  static getAuthToken() {
    return localStorage.getItem('heartrisk_token');
  }

  static setGuestToken(predictionId, token) {
    if (!predictionId || !token) return;
    try {
      const map = JSON.parse(sessionStorage.getItem('hdp_guest_tokens') || '{}');
      map[predictionId] = token;
      sessionStorage.setItem('hdp_guest_tokens', JSON.stringify(map));
    } catch (e) {
      console.warn('Could not store guest token:', e);
    }
  }

  static getGuestToken(predictionId) {
    if (!predictionId) return null;
    try {
      const map = JSON.parse(sessionStorage.getItem('hdp_guest_tokens') || '{}');
      return map[predictionId] || null;
    } catch (e) {
      return null;
    }
  }

  static getHeaders(customHeaders = {}, endpoint = '') {
    const headers = {
      'Content-Type': 'application/json',
      'Accept': 'application/json',
      ...customHeaders
    };

    const token = this.getAuthToken();
    if (token) {
      headers['Authorization'] = `Bearer ${token}`;
    }

    const match = endpoint.match(/^\/predictions\/([^\/?]+)/);
    if (match && match[1] && !headers['X-Guest-Token']) {
      const guestToken = this.getGuestToken(match[1]);
      if (guestToken) {
        headers['X-Guest-Token'] = guestToken;
      }
    }

    return headers;
  }

  static async request(endpoint, options = {}) {
    const url = `${API_BASE}${endpoint}`;
    const headers = this.getHeaders(options.headers, endpoint);

    const config = {
      ...options,
      headers
    };

    try {
      const response = await fetch(url, config);

      // Handle 401 Unauthorized
      if (response.status === 401) {
        // If unauthorized and we had a token, it might be expired
        if (this.getAuthToken() && !endpoint.includes('/auth/login')) {
          localStorage.removeItem('heartrisk_token');
          localStorage.removeItem('heartrisk_user');
          if (window.location.pathname.includes('dashboard') || 
              window.location.pathname.includes('history') || 
              window.location.pathname.includes('admin')) {
            window.location.href = '/login.html?expired=true';
          }
        }
      }

      // If response is PDF blob
      const contentType = response.headers.get('content-type');
      if (contentType && contentType.includes('application/pdf')) {
        if (!response.ok) {
          throw new Error('Failed to generate PDF report');
        }
        return await response.blob();
      }

      // Parse JSON
      let data;
      try {
        data = await response.json();
      } catch (err) {
        data = null;
      }

      if (!response.ok) {
        const errorMessage = data?.message || data?.error || `HTTP error ${response.status}`;
        const error = new Error(errorMessage);
        error.status = response.status;
        error.details = data?.validationErrors || data?.details;
        throw error;
      }

      return data;
    } catch (err) {
      console.error(`API Error on [${options.method || 'GET'}] ${endpoint}:`, err);
      throw err;
    }
  }

  static get(endpoint) {
    return this.request(endpoint, { method: 'GET' });
  }

  static post(endpoint, body) {
    return this.request(endpoint, {
      method: 'POST',
      body: JSON.stringify(body)
    });
  }

  static put(endpoint, body) {
    return this.request(endpoint, {
      method: 'PUT',
      body: JSON.stringify(body)
    });
  }

  static delete(endpoint) {
    return this.request(endpoint, { method: 'DELETE' });
  }

  static async downloadPdf(predictionId) {
    const blob = await this.request(`/predictions/${predictionId}/report`, { method: 'GET' });
    const blobUrl = window.URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = blobUrl;
    a.download = `HeartDisease_Report_${predictionId}.pdf`;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    window.URL.revokeObjectURL(blobUrl);
  }
}
