/**
 * Authentication and Session Management for Heart Disease Prediction
 */

const Auth = {
  getToken() {
    return localStorage.getItem('heartrisk_token');
  },

  getUser() {
    const raw = localStorage.getItem('heartrisk_user');
    try {
      return raw ? JSON.parse(raw) : null;
    } catch (e) {
      return null;
    }
  },

  isAuthenticated() {
    return !!this.getToken() && !!this.getUser();
  },

  isAdmin() {
    const user = this.getUser();
    return user && user.role === 'ROLE_ADMIN';
  },

  setSession(authResponse) {
    localStorage.setItem('heartrisk_token', authResponse.token);
    localStorage.setItem('heartrisk_user', JSON.stringify({
      id: authResponse.id,
      name: authResponse.name,
      email: authResponse.email,
      role: authResponse.role
    }));
  },

  clearSession() {
    localStorage.removeItem('heartrisk_token');
    localStorage.removeItem('heartrisk_user');
  },

  async login(email, password) {
    const response = await ApiClient.post('/auth/login', { email, password });
    this.setSession(response);
    return response;
  },

  async register(name, email, password) {
    const response = await ApiClient.post('/auth/register', { name, email, password });
    this.setSession(response);
    return response;
  },

  logout() {
    this.clearSession();
    window.location.href = '/login.html';
  },

  requireAuth(redirect = '/login.html') {
    if (!this.isAuthenticated()) {
      window.location.href = redirect;
      return false;
    }
    return true;
  },

  requireAdmin(redirect = '/dashboard.html') {
    if (!this.requireAuth('/login.html')) return false;
    if (!this.isAdmin()) {
      window.location.href = redirect;
      return false;
    }
    return true;
  },

  escapeHtml(text) {
    if (text === null || text === undefined) return '';
    return String(text)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  },

  renderNavbar() {
    const navContainer = document.getElementById('navbar-auth-section');
    if (!navContainer) return;

    const user = this.getUser();
    const isAuth = this.isAuthenticated();
    const admin = this.isAdmin();

    if (isAuth && user) {
      const safeFirstName = this.escapeHtml((user.name || 'User').split(' ')[0]);
      const safeEmail = this.escapeHtml(user.email || '');
      navContainer.innerHTML = `
        <li class="nav-item">
          <a class="nav-link" href="/dashboard.html">
            <i class="bi bi-speedometer2 me-1"></i> Dashboard
          </a>
        </li>
        <li class="nav-item">
          <a class="nav-link" href="/history.html">
            <i class="bi bi-clock-history me-1"></i> History
          </a>
        </li>
        ${admin ? `
        <li class="nav-item dropdown">
          <a class="nav-link dropdown-toggle text-primary fw-bold" href="#" id="adminDropdown" role="button" data-bs-toggle="dropdown" aria-expanded="false">
            <i class="bi bi-shield-lock-fill me-1"></i> Admin
          </a>
          <ul class="dropdown-menu dropdown-menu-end shadow-sm" aria-labelledby="adminDropdown">
            <li><a class="dropdown-item" href="/admin/dashboard.html"><i class="bi bi-graph-up me-2"></i>Admin Dashboard</a></li>
            <li><a class="dropdown-item" href="/admin/users.html"><i class="bi bi-people me-2"></i>User Management</a></li>
            <li><a class="dropdown-item" href="/admin/predictions.html"><i class="bi bi-database-check me-2"></i>All Predictions</a></li>
          </ul>
        </li>
        ` : ''}
        <li class="nav-item dropdown ms-lg-2">
          <a class="btn btn-sm btn-outline-primary dropdown-toggle d-flex align-items-center gap-1" href="#" id="userMenu" role="button" data-bs-toggle="dropdown" aria-expanded="false">
            <i class="bi bi-person-circle"></i>
            <span class="d-none d-md-inline">${safeFirstName}</span>
          </a>
          <ul class="dropdown-menu dropdown-menu-end shadow-sm" aria-labelledby="userMenu">
            <li class="dropdown-header text-truncate" style="max-width: 200px;">${safeEmail}</li>
            <li><a class="dropdown-item" href="/profile.html"><i class="bi bi-person me-2"></i>My Profile</a></li>
            <li><hr class="dropdown-divider"></li>
            <li><a class="dropdown-item text-danger" href="#" onclick="Auth.logout()"><i class="bi bi-box-arrow-right me-2"></i>Sign Out</a></li>
          </ul>
        </li>
      `;
    } else {
      navContainer.innerHTML = `
        <li class="nav-item">
          <a class="nav-link" href="/login.html">
            <i class="bi bi-box-arrow-in-right me-1"></i> Sign In
          </a>
        </li>
        <li class="nav-item ms-lg-2">
          <a class="btn btn-sm btn-primary" href="/register.html">
            <i class="bi bi-person-plus me-1"></i> Register
          </a>
        </li>
      `;
    }
  }
};

// Automatically render navbar when DOM is ready
document.addEventListener('DOMContentLoaded', () => {
  Auth.renderNavbar();
});
