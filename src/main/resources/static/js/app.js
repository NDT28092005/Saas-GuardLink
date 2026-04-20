/**
 * GUARDLINK SPA Logic
 * ─────────────────────────────────────────────
 * Handles: OAuth2 token interception, SPA state switching,
 * sidebar tab navigation, scroll animations, and chart rendering.
 */

document.addEventListener('DOMContentLoaded', () => {

    /* ============================================
       DOM ELEMENTS
       ============================================ */

    // Pages & Overlays
    const landingPage = document.getElementById('landing-page');
    const loginOverlay = document.getElementById('login-overlay');
    const dashboardPage = document.getElementById('dashboard-page');

    // Header & Mobile Nav
    const mainHeader = document.getElementById('main-header');
    const hamburgerBtn = document.getElementById('hamburger-btn');
    const mobileNavOverlay = document.getElementById('mobile-nav-overlay');

    // Auth Buttons
    const btnLoginHeader = document.getElementById('btn-login-header');
    const btnLoginMobile = document.getElementById('btn-login-mobile');
    const btnLoginClose = document.getElementById('btn-login-close');
    const btnCtaHero = document.getElementById('btn-cta-hero');
    const btnCtaPricing = document.getElementById('btn-cta-pricing');
    const loginForm = document.getElementById('login-form');
    const btnLoginGoogle = document.getElementById('btn-login-google');
    const btnLogout = document.getElementById('btn-logout');

    // Dashboard Elements
    const sidebar = document.getElementById('sidebar');
    const sidebarToggle = document.getElementById('sidebar-toggle');
    const topbarTitle = document.getElementById('topbar-title-text');
    const chartCanvas = document.getElementById('chart-canvas');
    const chartLabels = document.getElementById('chart-labels');

    // Create Sidebar Mobile Backdrop
    const sidebarBackdrop = document.createElement('div');
    sidebarBackdrop.className = 'sidebar-backdrop';
    if (dashboardPage) {
        dashboardPage.appendChild(sidebarBackdrop);
    }

    // Inject spin animation once
    if (!document.getElementById('spin-style')) {
        const style = document.createElement('style');
        style.id = 'spin-style';
        style.innerHTML = `@keyframes spin { 100% { transform: rotate(360deg); } } .spin { animation: spin 1s linear infinite; }`;
        document.head.appendChild(style);
    }

    /* ============================================
       TASK 1: OAUTH2 TOKEN INTERCEPTION
       Checks URL for ?token=... on page load.
       If found: saves JWT, cleans URL, shows dashboard.
       ============================================ */

    // Decode JWT Helper
    const parseJwt = (token) => {
        try {
            const base64Url = token.split('.')[1];
            const base64 = base64Url.replace(/-/g, '+').replace(/_/g, '/');
            const jsonPayload = decodeURIComponent(window.atob(base64).split('').map(function(c) {
                return '%' + ('00' + c.charCodeAt(0).toString(16)).slice(-2);
            }).join(''));
            return JSON.parse(jsonPayload);
        } catch(e) {
            return null;
        }
    };

    // Update User UI
    const updateUserUI = (token) => {
        const payload = parseJwt(token);
        if (payload && payload.sub) {
            const email = payload.sub;
            const name = email.split('@')[0];
            
            const userAvatar = document.querySelector('.user-avatar');
            const userName = document.querySelector('.user-name');
            const userRole = document.querySelector('.user-role');
            
            if (userAvatar) {
                userAvatar.textContent = name.substring(0, 2).toUpperCase();
            }
            if (userName) {
                userName.textContent = name;
            }
            if (userRole) {
                userRole.textContent = 'Demo Account'; // Placeholder
            }
        }
    };

    const checkOAuthToken = () => {
        const params = new URLSearchParams(window.location.search);
        const token = params.get('token');

        if (token) {
            localStorage.setItem('jwt_token', token);
            const cleanUrl = window.location.origin + window.location.pathname;
            history.replaceState(null, '', cleanUrl);
            
            updateUserUI(token);
            showDashboard();
            return true;
        }

        const existingToken = localStorage.getItem('jwt_token');
        if (existingToken) {
            updateUserUI(existingToken);
            showDashboard();
            return true;
        }

        return false;
    };



    /* ============================================
       SPA STATE SWITCHING
       ============================================ */

    // Show Login Modal
    const showLoginModal = (e) => {
        if (e) e.preventDefault();
        landingPage.classList.add('dimmed');
        loginOverlay.classList.add('active');
        mobileNavOverlay.classList.remove('active');
    };

    // Hide Login Modal
    const hideLoginModal = () => {
        landingPage.classList.remove('dimmed');
        loginOverlay.classList.remove('active');
    };

    // Show Dashboard (called after successful login or token detection)
    function showDashboard() {
        // Hide Landing + Login
        landingPage.classList.add('hidden');
        loginOverlay.classList.remove('active');

        // Show Dashboard
        dashboardPage.classList.add('active');
        window.scrollTo(0, 0);

        // Load real data
        loadDashboardData();

        // Render chart
        renderChart();
    }

    // Handle Form Login (simulated)
    const loginToDashboard = (e) => {
        if (e) e.preventDefault();

        const btn = document.getElementById('btn-login-submit');
        const isFormSubmit = (e && (e.target.id === 'login-form' || e.target.id === 'btn-login-submit'));

        if (isFormSubmit && btn) {
            btn.innerHTML = '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" class="spin"><circle cx="12" cy="12" r="10" opacity="0.3"/><path d="M12 2a10 10 0 0 1 10 10"/></svg> Đang xử lý...';
            btn.style.opacity = '0.8';
            btn.disabled = true;
        }

        // Simulate network delay
        setTimeout(() => {
            // Save a dummy token for demo
            localStorage.setItem('jwt_token', 'demo_token_' + Date.now());

            if (btn) {
                btn.textContent = 'Đăng nhập';
                btn.style.opacity = '1';
                btn.disabled = false;
            }

            showDashboard();
        }, 800);
    };

    // Logout
    const logout = () => {
        // Clear JWT
        localStorage.removeItem('jwt_token');

        dashboardPage.classList.remove('active');

        setTimeout(() => {
            landingPage.classList.remove('hidden');
            landingPage.classList.remove('dimmed');
            window.scrollTo(0, 0);

            sidebar.classList.remove('open');
            sidebarBackdrop.classList.remove('active');

            // Reset to dashboard tab
            switchTab('section-dashboard');
        }, 300);
    };


    /* ============================================
       TASK 2: TAB SWITCHING (switchTab function)
       ============================================ */

    async function loadDashboardData() {
        const token = localStorage.getItem('jwt_token');
        if (!token) return;

        try {
            const res = await fetch('/api/v1/dashboard', {
                headers: { 'Authorization': 'Bearer ' + token }
            });
            const json = await res.json();

            if (res.ok && json.data) {
                const d = json.data;
                
                // Update KPI Cards
                const revEl = document.getElementById('dash-revenue');
                const cvrEl = document.getElementById('dash-cvr');
                const clickEl = document.getElementById('dash-clicks');
                const liveEl = document.getElementById('dash-live-links');

                if (revEl) revEl.textContent = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(d.totalRevenue);
                if (cvrEl) cvrEl.textContent = d.avgCvr.toFixed(2) + '%';
                if (clickEl) clickEl.textContent = d.totalClicks.toLocaleString();
                if (liveEl) liveEl.textContent = d.liveLinkCount.toLocaleString();

                // Update Top Campaigns Table
                const topBody = document.getElementById('dash-top-campaigns-body');
                if (topBody) {
                    if (d.topCampaigns && d.topCampaigns.length > 0) {
                        topBody.innerHTML = d.topCampaigns.map(c => `
                            <tr>
                                <td><div style="font-weight: 600;">${c.name}</div><div style="font-size: 11px; color: var(--text-tertiary);">${c.category}</div></td>
                                <td><span class="badge-platform">${c.platform}</span></td>
                                <td>${c.clicks.toLocaleString()}</td>
                                <td>${new Intl.NumberFormat('vi-VN').format(c.revenue)}₫</td>
                                <td><span style="color: var(--green); font-weight: 600;">${c.cvr.toFixed(2)}%</span></td>
                            </tr>
                        `).join('');
                    } else {
                        topBody.innerHTML = '<tr><td colspan="5" style="text-align: center; padding: 20px; color: var(--text-tertiary);">Chưa có dữ liệu hiệu suất. Hãy bắt đầu tracking!</td></tr>';
                    }
                }
            }

            // --- Load Insights (Action Center) ---
            const insightRes = await fetch('/api/v1/insights', {
                headers: { 'Authorization': 'Bearer ' + token }
            });
            const insightJson = await insightRes.json();
            const actionGrid = document.getElementById('action-center-grid');

            if (insightRes.ok && insightJson.data && actionGrid) {
                const insights = insightJson.data;
                if (insights.length > 0) {
                    actionGrid.innerHTML = insights.map(ins => {
                        let badgeClass = 'badge-warning';
                        let cardClass = 'alert-warning';
                        if (ins.type === 'DEAD_LINK') { badgeClass = 'badge-critical'; cardClass = 'alert-critical'; }
                        if (ins.type === 'OPPORTUNITY') { badgeClass = 'badge-success'; cardClass = 'alert-success'; }

                        return `
                            <div class="alert-card ${cardClass} glass-panel">
                                <div class="alert-indicator"></div>
                                <div class="alert-body">
                                    <div class="alert-top">
                                        <span class="alert-badge ${badgeClass}">${ins.type}</span>
                                        <span class="alert-time">${new Date(ins.createdAt).toLocaleTimeString([], {hour: '2-digit', minute:'2-digit'})}</span>
                                    </div>
                                    <h4 class="alert-title">${ins.title}</h4>
                                    <p class="alert-desc">${ins.message}</p>
                                    <div class="alert-actions">
                                        <button class="btn btn-sm btn-ghost" onclick="this.closest('.alert-card').remove()">Bỏ qua</button>
                                    </div>
                                </div>
                            </div>
                        `;
                    }).join('');
                } else {
                    actionGrid.innerHTML = '<div class="glass-panel" style="grid-column: 1/-1; padding: 30px; text-align: center; color: var(--text-tertiary); border-radius: 12px;">✅ Hệ thống đang hoạt động ổn định. Không có cảnh báo mới.</div>';
                }
            }
        } catch (err) {
            console.error('Lỗi khi tải dashboard:', err);
        }
    }
    async function loadAnalyticsData() {
        const token = localStorage.getItem('jwt_token');
        if (!token) return;

        const platList = document.getElementById('analytics-platform-list');
        const statusList = document.getElementById('analytics-status-list');

        try {
            const res = await fetch('/api/v1/campaigns/analytics', {
                headers: { 'Authorization': 'Bearer ' + token }
            });
            const json = await res.json();

            if (res.ok && json.data) {
                const d = json.data;
                
                // Update KPI totals
                const avgCvrEl = document.getElementById('analytics-avg-cvr');
                const totalRevEl = document.getElementById('analytics-total-revenue');
                const totalClickEl = document.getElementById('analytics-total-clicks');

                if (avgCvrEl) avgCvrEl.textContent = (d.avgCvr || 0).toFixed(2) + '%';
                if (totalRevEl) totalRevEl.textContent = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(d.totalRevenue || 0);
                if (totalClickEl) totalClickEl.textContent = (d.totalClicks || 0).toLocaleString();

                // Update Platform List
                if (platList) {
                    if (d.platformStats && d.platformStats.length > 0) {
                        platList.innerHTML = d.platformStats.map(ps => `
                            <div class="glass-panel" style="padding: 15px; display: flex; justify-content: space-between; align-items: center; border-radius: 10px;">
                                <div>
                                    <div style="font-weight: 700;">${ps.platform || 'N/A'}</div>
                                    <div style="font-size: 0.8rem; color: var(--text-tertiary);">${(ps.clicks || 0).toLocaleString()} Click</div>
                                </div>
                                <div style="text-align: right;">
                                    <div style="font-weight: 700; color: var(--green);">${new Intl.NumberFormat('vi-VN').format(ps.revenue || 0)}₫</div>
                                    <div style="font-size: 0.8rem; color: var(--blue);">CVR: ${(ps.cvr || 0).toFixed(2)}%</div>
                                </div>
                            </div>
                        `).join('');
                    } else {
                        platList.innerHTML = '<div style="text-align: center; color: var(--text-tertiary); padding: 20px;">Chưa có dữ liệu theo nền tảng.</div>';
                    }
                }

                // Update Status List
                if (statusList) {
                    if (d.statusStats && d.statusStats.length > 0) {
                        statusList.innerHTML = d.statusStats.map(ss => {
                            let dotClass = 'status-dot';
                            if (ss.status === 'LIVE') dotClass += ' status-ok';
                            else if (ss.status === 'DEAD') dotClass += ' status-error';
                            else dotClass += ' status-warn';

                            return `
                                <div class="glass-panel" style="padding: 15px; display: flex; justify-content: space-between; align-items: center; border-radius: 10px;">
                                    <div style="display: flex; align-items: center; gap: 10px;">
                                        <span class="${dotClass}"></span>
                                        <span style="font-weight: 600;">${ss.status || 'UNKNOWN'}</span>
                                    </div>
                                    <div style="font-weight: 700;">${ss.count || 0} link</div>
                                </div>
                            `;
                        }).join('');
                    } else {
                        statusList.innerHTML = '<div style="text-align: center; color: var(--text-tertiary); padding: 20px;">Chưa có dữ liệu trạng thái link.</div>';
                    }
                }
            } else {
                if (platList) platList.innerHTML = '<div style="text-align: center; color: var(--text-tertiary); padding: 20px;">Không thể tải dữ liệu từ máy chủ.</div>';
                if (statusList) statusList.innerHTML = '<div style="text-align: center; color: var(--text-tertiary); padding: 20px;">Không thể tải dữ liệu từ máy chủ.</div>';
            }
        } catch (err) {
            console.error('Lỗi khi tải analytics:', err);
            if (platList) platList.innerHTML = '<div style="text-align: center; color: var(--red); padding: 20px;">Lỗi kết nối API.</div>';
            if (statusList) statusList.innerHTML = '<div style="text-align: center; color: var(--red); padding: 20px;">Lỗi kết nối API.</div>';
        }
    }

    const TAB_TITLES = {
        'section-dashboard': 'Dashboard',
        'section-links': 'Quản lý Link',
        'section-analytics': 'Phân tích',
        'section-routing': 'Smart Routing',
        'section-settings': 'Cài đặt',
        'section-guide': 'Hướng Dẫn Sử Dụng'
    };

    function switchTab(tabId) {
        // 1. Hide all dashboard sections
        const allSections = document.querySelectorAll('.dashboard-section');
        allSections.forEach(sec => {
            sec.style.display = 'none';
        });

        // 2. Show the target section
        const targetSection = document.getElementById(tabId);
        if (targetSection) {
            targetSection.style.display = 'block';
            
            // Reload dashboard data if switching to dashboard
            if (tabId === 'section-dashboard') {
                loadDashboardData();
            }
            // Load analytics data if switching to analytics
            if (tabId === 'section-analytics') {
                loadAnalyticsData();
            }
        }

        // 3. Update sidebar active state
        const sidebarLinks = document.querySelectorAll('.sidebar-link');
        sidebarLinks.forEach(link => {
            link.classList.remove('active');
            if (link.getAttribute('data-tab') === tabId) {
                link.classList.add('active');
            }
        });

        // 4. Update topbar title
        if (topbarTitle && TAB_TITLES[tabId]) {
            topbarTitle.textContent = TAB_TITLES[tabId];
        }

        // 5. On mobile, close sidebar
        if (window.innerWidth <= 768) {
            sidebar.classList.remove('open');
            sidebarBackdrop.classList.remove('active');
        }
    }


    /* ============================================
       EVENT LISTENERS
       ============================================ */

    // Auth flow
    if (btnLoginHeader) btnLoginHeader.addEventListener('click', showLoginModal);
    if (btnLoginMobile) btnLoginMobile.addEventListener('click', showLoginModal);
    if (btnCtaHero) btnCtaHero.addEventListener('click', showLoginModal);
    if (btnCtaPricing) btnCtaPricing.addEventListener('click', showLoginModal);
    if (btnLoginClose) btnLoginClose.addEventListener('click', hideLoginModal);
    if (loginForm) loginForm.addEventListener('submit', loginToDashboard);
    // Note: btnLoginGoogle is now an <a> tag that navigates to /oauth2/authorization/google
    // So we do NOT attach a click listener that prevents default. The browser will navigate.
    if (btnLogout) btnLogout.addEventListener('click', logout);

    // Close modal on Escape or backdrop click
    window.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && loginOverlay.classList.contains('active')) {
            hideLoginModal();
        }
    });

    loginOverlay.addEventListener('click', (e) => {
        if (e.target === loginOverlay) {
            hideLoginModal();
        }
    });

    // Sidebar link click -> switchTab
    const sidebarLinks = document.querySelectorAll('.sidebar-link');
    sidebarLinks.forEach(link => {
        link.addEventListener('click', (e) => {
            e.preventDefault();
            const tabId = link.getAttribute('data-tab');
            if (tabId) {
                switchTab(tabId);
            }
        });
    });

    // Sidebar mobile toggle
    if (sidebarToggle) {
        sidebarToggle.addEventListener('click', () => {
            sidebar.classList.add('open');
            sidebarBackdrop.classList.add('active');
        });
    }

    sidebarBackdrop.addEventListener('click', () => {
        sidebar.classList.remove('open');
        sidebarBackdrop.classList.remove('active');
    });


    /* ============================================
       LANDING PAGE INTERACTIONS
       ============================================ */

    // Header scroll effect
    window.addEventListener('scroll', () => {
        if (mainHeader && window.scrollY > 20) {
            mainHeader.classList.add('scrolled');
        } else if (mainHeader) {
            mainHeader.classList.remove('scrolled');
        }
    });

    // Mobile Nav Toggle
    if (hamburgerBtn) {
        hamburgerBtn.addEventListener('click', () => {
            mobileNavOverlay.classList.toggle('active');
        });
    }

    if (mobileNavOverlay) {
        mobileNavOverlay.addEventListener('click', (e) => {
            if (e.target === mobileNavOverlay) {
                mobileNavOverlay.classList.remove('active');
            }
        });
    }

    // Smooth Scrolling for anchor links
    document.querySelectorAll('a[href^="#"]').forEach(anchor => {
        anchor.addEventListener('click', function (e) {
            if (this.getAttribute('href') === '#') return;
            e.preventDefault();
            if (mobileNavOverlay) mobileNavOverlay.classList.remove('active');

            const targetId = this.getAttribute('href');
            const targetElement = document.querySelector(targetId);

            if (targetElement) {
                const headerOffset = 80;
                const elementPosition = targetElement.getBoundingClientRect().top;
                const offsetPosition = elementPosition + window.pageYOffset - headerOffset;

                window.scrollTo({
                    top: offsetPosition,
                    behavior: "smooth"
                });
            }
        });
    });

    // Intersection Observer for scroll-in animations
    const observer = new IntersectionObserver((entries) => {
        entries.forEach(entry => {
            if (entry.isIntersecting) {
                entry.target.classList.add('visible');
            }
        });
    }, { root: null, rootMargin: '0px', threshold: 0.15 });

    document.querySelectorAll('.animate-on-scroll').forEach(el => observer.observe(el));


    /* ============================================
       DASHBOARD: CHART RENDERING
       ============================================ */

    let chartRendered = false;

    const renderChart = (clickData = [0, 0, 0, 0, 0, 0, 0], revData = [0, 0, 0, 0, 0, 0, 0]) => {
        if (!chartCanvas || !chartLabels) return;
        
        const days = ['T2', 'T3', 'T4', 'T5', 'T6', 'T7', 'CN'];
        
        chartCanvas.innerHTML = '';
        chartLabels.innerHTML = '';

        days.forEach((day, index) => {
            const labelEl = document.createElement('div');
            labelEl.className = 'chart-label';
            labelEl.textContent = day;
            chartLabels.appendChild(labelEl);

            const groupEl = document.createElement('div');
            groupEl.className = 'chart-bar-group';

            const clickBar = document.createElement('div');
            clickBar.className = 'chart-bar bar-clicks';
            clickBar.title = `Clicks: ${clickData[index] || 0}`;

            const revBar = document.createElement('div');
            revBar.className = 'chart-bar bar-revenue';
            revBar.title = `Revenue: ${revData[index] || 0}`;

            groupEl.appendChild(clickBar);
            groupEl.appendChild(revBar);
            chartCanvas.appendChild(groupEl);

            // Staggered animation
            setTimeout(() => {
                clickBar.style.height = (clickData[index] > 0 ? Math.min(clickData[index], 100) : 1) + '%';
                revBar.style.height = (revData[index] > 0 ? Math.min(revData[index], 100) : 1) + '%';
            }, 100 + (index * 100));
        });
    };


    /* ============================================
       ROUTING RULES MANAGEMENT
       ============================================ */

    const rulesContainer = document.getElementById('routing-rules-container');
    const ruleModalOverlay = document.getElementById('rule-modal-overlay');
    const btnAddRule = document.getElementById('btn-add-rule');
    const btnRuleClose = document.getElementById('btn-rule-close');
    const ruleForm = document.getElementById('rule-form');
    
    const ruleIdInput = document.getElementById('rule-id');
    const ruleNameInput = document.getElementById('rule-name');
    const ruleConditionInput = document.getElementById('rule-condition');
    const ruleActionInput = document.getElementById('rule-action');
    const ruleTargetUrlInput = document.getElementById('rule-target-url');
    const ruleStatusInput = document.getElementById('rule-status');
    const ruleModalTitle = document.getElementById('rule-modal-title');

    let routingRules = [
        { id: 1, name: "Bảo vệ lỗi 404/500", condition: "Link URL trả mã lỗi 404, 500", action: "Chuyển hướng tới: Link Dự Phòng Chung (#RP-001)", status: true },
        { id: 2, name: "Tối ưu hóa CVR Lazada", condition: "CVR giảm trên 20% trong vòng 6h", action: "Gửi thông báo Telegram + Tạm dừng chiến dịch", status: false }
    ];

    const renderRules = () => {
        if (!rulesContainer) return;
        rulesContainer.innerHTML = '';
        
        if (routingRules.length === 0) {
            rulesContainer.innerHTML = '<p style="color: var(--text-tertiary); text-align: center; padding: 20px;">Chưa có luật định tuyến nào.</p>';
            return;
        }

        routingRules.forEach(rule => {
            const statusClass = rule.status ? 'rule-active' : 'rule-paused';
            const statusText = rule.status ? 'Đang bật' : 'Tạm tắt';
            
            const ruleEl = document.createElement('div');
            ruleEl.className = 'rule-item';
            ruleEl.style.cssText = 'border: 1px solid #e2e8f0; border-radius: 8px; margin-bottom: 12px; padding: 16px;';
            ruleEl.innerHTML = `
                <div style="display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 12px;">
                    <div>
                        <span class="rule-status ${statusClass}" style="margin-right: 8px;">${statusText}</span>
                        <strong>${rule.name}</strong>
                    </div>
                    <div style="display: flex; gap: 8px;">
                        <button class="btn btn-ghost btn-sm" onclick="window.editRule(${rule.id})" title="Sửa"><svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg></button>
                        <button class="btn btn-ghost btn-sm" onclick="window.deleteRule(${rule.id})" title="Xóa" style="color: var(--red);"><svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg></button>
                    </div>
                </div>
                <div style="font-size: 0.9rem;">
                    <span class="rule-if">NẾU</span> ${rule.condition} <br>
                    <span style="display: inline-block; margin-top: 8px;">
                        <span class="rule-then">→</span> ${rule.action}
                    </span>
                    ${rule.targetUrl ? `<br><span style="display: inline-block; margin-top: 4px; font-size: 0.85rem; color: var(--text-tertiary);"><span style="color: var(--green);">Link Dự Phòng:</span> <code>${rule.targetUrl}</code></span>` : ''}
                </div>
            `;
            rulesContainer.appendChild(ruleEl);
        });
    };

    const openRuleModal = (rule = null) => {
        if (!ruleModalOverlay) return;
        
        if (rule) {
            ruleModalTitle.textContent = "Sửa Luật Định Tuyến";
            ruleIdInput.value = rule.id;
            ruleNameInput.value = rule.name;
            ruleConditionInput.value = rule.condition;
            ruleActionInput.value = rule.action;
            if(rule.targetUrl) ruleTargetUrlInput.value = rule.targetUrl;
            ruleStatusInput.checked = rule.status;
        } else {
            ruleModalTitle.textContent = "Thêm Luật Định Tuyến";
            ruleIdInput.value = '';
            ruleNameInput.value = '';
            ruleConditionInput.value = '';
            ruleActionInput.value = '';
            if(ruleTargetUrlInput) ruleTargetUrlInput.value = '';
            ruleStatusInput.checked = true;
        }
        
        ruleModalOverlay.classList.add('active');
    };

    const closeRuleModal = () => {
        if (ruleModalOverlay) ruleModalOverlay.classList.remove('active');
    };

    window.editRule = (id) => {
        const rule = routingRules.find(r => r.id === id);
        if (rule) openRuleModal(rule);
    };

    window.deleteRule = (id) => {
        if (confirm("Bạn có chắc muốn xóa luật này?")) {
            routingRules = routingRules.filter(r => r.id !== id);
            renderRules();
        }
    };

    if (btnAddRule) btnAddRule.addEventListener('click', () => openRuleModal());
    if (btnRuleClose) btnRuleClose.addEventListener('click', closeRuleModal);
    
    if (ruleForm) {
        ruleForm.addEventListener('submit', (e) => {
            e.preventDefault();
            const id = ruleIdInput.value;
            const newRule = {
                id: id ? parseInt(id) : Date.now(),
                name: ruleNameInput.value,
                condition: ruleConditionInput.value,
                action: ruleActionInput.value,
                targetUrl: ruleTargetUrlInput ? ruleTargetUrlInput.value : '',
                status: ruleStatusInput.checked
            };

            if (id) {
                routingRules = routingRules.map(r => r.id === newRule.id ? newRule : r);
            } else {
                routingRules.push(newRule);
            }
            
            closeRuleModal();
            renderRules();
            
            const btn = document.getElementById('btn-save-rule');
            if(btn) {
                const oldTxt = btn.textContent;
                btn.textContent = 'Đã lưu ✓';
                setTimeout(() => btn.textContent = oldTxt, 2000);
            }
        });
    }

    renderRules();

    /* ============================================
       SETTINGS MANAGEMENT
       ============================================ */
    const settingsForm = document.getElementById('settings-form');
    const inputBotToken = document.getElementById('setting-bot-token');
    const inputChatId = document.getElementById('setting-chat-id');
    const inputAlertError = document.getElementById('setting-alert-error');

    const loadSettings = () => {
        const savedToken = localStorage.getItem('tg_bot_token');
        const savedChatId = localStorage.getItem('tg_chat_id');
        const savedAlert = localStorage.getItem('tg_alert_error');

        if (inputBotToken && savedToken) inputBotToken.value = savedToken;
        if (inputChatId && savedChatId) inputChatId.value = savedChatId;
        if (inputAlertError && savedAlert !== null) inputAlertError.checked = (savedAlert === 'true');
    };

    if (settingsForm) {
        settingsForm.addEventListener('submit', (e) => {
            e.preventDefault();
            const btn = document.getElementById('btn-save-settings');
            
            if (inputBotToken) localStorage.setItem('tg_bot_token', inputBotToken.value);
            if (inputChatId) localStorage.setItem('tg_chat_id', inputChatId.value);
            if (inputAlertError) localStorage.setItem('tg_alert_error', inputAlertError.checked);
            
            if(btn) {
                btn.innerHTML = '<span class="spin">↻</span> Đang lưu...';
                
                const jwtToken = localStorage.getItem('jwt_token');
                if (jwtToken && inputChatId && inputChatId.value) {
                    // Sync with Backend Cron Job
                    fetch('/api/v1/telegram/manual-connect', {
                        method: 'POST',
                        headers: {
                            'Content-Type': 'application/json',
                            'Authorization': 'Bearer ' + jwtToken
                        },
                        body: JSON.stringify({ chatId: inputChatId.value })
                    }).then(res => {
                        if (!res.ok) console.warn("Lỗi đồng bộ Backend Telegram");
                    }).catch(err => console.error("Network error: ", err));
                }

                setTimeout(() => {
                    btn.innerHTML = 'Đã Lưu Thành Công ✓';
                    btn.style.background = 'var(--green)';
                    
                    setTimeout(() => {
                        btn.textContent = 'Lưu Cấu Hình';
                        btn.style.background = '';
                    }, 2000);
                }, 500); // UI feel
            }
        });
    }

    const btnTestTele = document.getElementById('btn-test-tele');
    if (btnTestTele) {
        btnTestTele.addEventListener('click', () => {
            const botToken = localStorage.getItem('tg_bot_token');
            const chatId = localStorage.getItem('tg_chat_id');
            if(!botToken || !chatId) {
                alert("Vui lòng nhập Token và Chat ID trước khi gửi thử!");
                return;
            }
            
            const originalHTML = btnTestTele.innerHTML;
            btnTestTele.textContent = "Đang gửi...";
            const msg = encodeURIComponent("🔔 *AffiliSaaS Alert*\nĐây là tin nhắn gửi thử (Test) từ tài khoản của bạn trên trình duyệt!");
            
            fetch(`https://api.telegram.org/bot${botToken}/sendMessage?chat_id=${chatId}&text=${msg}&parse_mode=Markdown`)
                .then(res => res.json())
                .then(data => {
                    if(data.ok) {
                        btnTestTele.innerHTML = "Thành Công ✓";
                        btnTestTele.style.color = "var(--green)";
                        btnTestTele.style.borderColor = "var(--green)";
                    } else {
                        alert("Lỗi Telegram: " + data.description);
                        btnTestTele.innerHTML = "Lỗi!";
                        btnTestTele.style.color = "var(--red)";
                        btnTestTele.style.borderColor = "var(--red)";
                    }
                    setTimeout(() => {
                        btnTestTele.innerHTML = originalHTML;
                        btnTestTele.style.color = "";
                        btnTestTele.style.borderColor = "";
                    }, 3000);
                })
                .catch(err => {
                    alert("Lỗi kết nối: " + err.message);
                    btnTestTele.innerHTML = originalHTML;
                });
        });
    }

    /* ============================================
       SIMULATE ERROR (ACTION CENTER)
       ============================================ */
    const btnSimulateError = document.getElementById('btn-simulate-error');
    const actionCenterGrid = document.getElementById('action-center-grid');
    if (btnSimulateError && actionCenterGrid) {
        btnSimulateError.addEventListener('click', () => {
            const hasRule = routingRules.some(r => r.status && typeof r.condition === 'string' && (r.condition.includes('404') || r.condition.includes('500')));
            const ruleActive = routingRules.find(r => r.status && typeof r.condition === 'string' && (r.condition.includes('404') || r.condition.includes('500')));
            
            const randId = Math.floor(Math.random() * 10000);
            const alertCard = document.createElement('div');
            alertCard.className = 'alert-card alert-critical glass-panel';
            alertCard.style.animation = 'toastOut 0.5s ease reverse forwards'; // Uses existing toast animation
            
            let redirectText = "🚧 Link chưa được điều hướng.";
            let telegramActionText = "";
            
            if (hasRule) {
                redirectText = "✅ Smart Routing đã tự động chuyển 120 click sang Link Dự Phòng (#RP-001) trong 10ms. Luật áp dụng: " + ruleActive.name;
                
                const botToken = localStorage.getItem('tg_bot_token');
                const chatId = localStorage.getItem('tg_chat_id');
                const alertEnabled = localStorage.getItem('tg_alert_error') !== 'false';
                
                if (botToken && chatId && alertEnabled) {
                    const msg = encodeURIComponent(`🚨 *SỰ CỐ LINK AFFILIATE*\n1 Link Shopee (#SP-${randId}) vừa bị gãy (Lỗi 404).\n✅ Đã áp dụng Smart Routing tự động chuyển hướng.`);
                    fetch(`https://api.telegram.org/bot${botToken}/sendMessage?chat_id=${chatId}&text=${msg}&parse_mode=Markdown`);
                    telegramActionText = "<br><span style='color: var(--green); font-size: 0.8rem;'>* Đã bắn thông báo khẩn qua Telegram.</span>";
                }
            } else {
                 redirectText = "❌ <strong style='color:var(--red);'>Traffic đang thất thoát</strong> do chưa có luật Smart Routing bảo vệ lỗi 404/500!";
            }
            
            alertCard.innerHTML = `
                <div class="alert-indicator"></div>
                <div class="alert-body">
                    <div class="alert-top">
                        <span class="alert-badge badge-critical">MỚI! Lỗi 404</span>
                        <span class="alert-time">Vừa xong</span>
                    </div>
                    <h4 class="alert-title">Sự cố: Link Shopee #SP-${randId} đứt gãy</h4>
                    <p class="alert-desc" style="margin-top: 6px;">${redirectText}${telegramActionText}</p>
                    <div class="alert-actions" style="margin-top: 10px;">
                        <button class="btn btn-sm btn-ghost" onclick="this.closest('.alert-card').remove()">Bỏ qua / Ẩn</button>
                    </div>
                </div>
            `;
            
            actionCenterGrid.prepend(alertCard);
        });
    }

    loadSettings();

    /* ============================================
       CSV IMPORT, SHOPEE SYNC, DELETE DEMO
       ============================================ */

    const jwtHeaders = () => ({
        'Authorization': 'Bearer ' + (localStorage.getItem('jwt_token') || '')
    });

    // 1) CSV Upload
    const csvForm = document.getElementById('csv-upload-form');
    if (csvForm) {
        csvForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const fileInput = document.getElementById('csv-file-input');
            const resultDiv = document.getElementById('csv-upload-result');
            const btn = document.getElementById('btn-upload-csv');
            if (!fileInput.files.length) { alert('Vui lòng chọn file CSV!'); return; }

            const formData = new FormData();
            formData.append('file', fileInput.files[0]);
            btn.textContent = '⏳ Đang import...';
            btn.disabled = true;

            try {
                const res = await fetch('/api/v1/ingestion/csv', {
                    method: 'POST',
                    headers: jwtHeaders(),
                    body: formData
                });
                const json = await res.json();
                resultDiv.style.display = 'block';
                if (res.ok) {
                    const d = json.data;
                    resultDiv.innerHTML = `<span style="color: var(--green);">✅ Thành công: ${d.successCount}/${d.totalRecords} link đã import.</span>${d.errorCount > 0 ? `<br><span style="color: var(--yellow);">⚠️ ${d.errorCount} lỗi: ${d.errorDetails.substring(0,100)}</span>` : ''}`;
                } else {
                    resultDiv.innerHTML = `<span style="color: var(--red);">❌ ${json.message || 'Lỗi upload'}</span>`;
                }
            } catch(err) {
                resultDiv.style.display = 'block';
                resultDiv.innerHTML = `<span style="color: var(--red);">❌ Lỗi kết nối: ${err.message}</span>`;
            }
            btn.textContent = 'Upload & Import';
            btn.disabled = false;
        });
    }

    // 2) Shopee Cookie
    const btnSaveCookie = document.getElementById('btn-save-shopee-cookie');
    const btnSyncShopee = document.getElementById('btn-sync-shopee');
    const shopeeResult = document.getElementById('shopee-sync-result');

    if (btnSaveCookie) {
        btnSaveCookie.addEventListener('click', async () => {
            const cookies = document.getElementById('shopee-cookie-input').value;
            if (!cookies.trim()) { alert('Vui lòng nhập cookie!'); return; }
            btnSaveCookie.textContent = '⏳ Đang lưu...';
            try {
                const res = await fetch('/api/v1/scraper/shopee/cookies', {
                    method: 'POST',
                    headers: { ...jwtHeaders(), 'Content-Type': 'application/json' },
                    body: JSON.stringify({ cookies })
                });
                const json = await res.json();
                shopeeResult.style.display = 'block';
                shopeeResult.innerHTML = res.ok
                    ? `<span style="color: var(--green);">✅ ${json.message || 'Lưu cookie thành công!'}</span>`
                    : `<span style="color: var(--red);">❌ ${json.error || 'Lỗi'}</span>`;
            } catch(err) {
                shopeeResult.style.display = 'block';
                shopeeResult.innerHTML = `<span style="color: var(--red);">❌ Lỗi: ${err.message}</span>`;
            }
            btnSaveCookie.textContent = 'Lưu Cookie';
        });
    }

    if (btnSyncShopee) {
        btnSyncShopee.addEventListener('click', async () => {
            btnSyncShopee.textContent = '⏳ Đang đồng bộ...';
            try {
                const res = await fetch('/api/v1/scraper/shopee/sync', {
                    method: 'POST',
                    headers: jwtHeaders()
                });
                const json = await res.json();
                shopeeResult.style.display = 'block';
                shopeeResult.innerHTML = res.ok
                    ? `<span style="color: var(--green);">✅ Đồng bộ Shopee đã được kích hoạt!</span>`
                    : `<span style="color: var(--red);">❌ ${json.error || 'Lỗi đồng bộ'}</span>`;
            } catch(err) {
                shopeeResult.style.display = 'block';
                shopeeResult.innerHTML = `<span style="color: var(--red);">❌ Lỗi: ${err.message}</span>`;
            }
            btnSyncShopee.textContent = 'Đồng bộ ngay';
        });
    }

    // 3) Delete Demo
    const btnDeleteDemo = document.getElementById('btn-delete-demo');
    if (btnDeleteDemo) {
        btnDeleteDemo.addEventListener('click', async () => {
            if (!confirm('⚠️ Xóa TẤT CẢ dữ liệu DEMO?\n\nHành động này KHÔNG THỂ hoàn tác!')) return;
            const resultDiv = document.getElementById('delete-demo-result');
            btnDeleteDemo.textContent = '⏳ Đang xóa...';
            btnDeleteDemo.disabled = true;
            try {
                const res = await fetch('/api/v1/campaigns/demo', {
                    method: 'DELETE',
                    headers: jwtHeaders()
                });
                const json = await res.json();
                resultDiv.style.display = 'block';
                resultDiv.innerHTML = res.ok
                    ? `<span style="color: var(--green);">✅ ${json.message || 'Đã xóa dữ liệu demo!'}</span>`
                    : `<span style="color: var(--red);">❌ ${json.message || 'Lỗi'}</span>`;
                if (res.ok) loadCampaignsTable();
            } catch(err) {
                resultDiv.style.display = 'block';
                resultDiv.innerHTML = `<span style="color: var(--red);">❌ ${err.message}</span>`;
            }
            btnDeleteDemo.textContent = 'Xóa tất cả dữ liệu Demo';
            btnDeleteDemo.disabled = false;
        });
    }

    // 4) Delete ALL campaigns
    const btnDeleteAll = document.getElementById('btn-delete-all-campaigns');
    if (btnDeleteAll) {
        btnDeleteAll.addEventListener('click', async () => {
            if (!confirm('🚨 CẢNH BÁO NGHIÊM TRỌNG!\n\nBạn sắp xóa TẤT CẢ chiến dịch (bao gồm cả dữ liệu thật).\n\nHành động này KHÔNG THỂ hoàn tác!\n\nBấm OK để tiếp tục.')) return;
            const resultDiv = document.getElementById('delete-demo-result');
            btnDeleteAll.textContent = '⏳ Đang xóa...';
            btnDeleteAll.disabled = true;
            try {
                // Get all campaigns then delete one by one
                const listRes = await fetch('/api/v1/campaigns', { headers: jwtHeaders() });
                const listJson = await listRes.json();
                if (listRes.ok && listJson.data) {
                    let deleted = 0;
                    for (const c of listJson.data) {
                        await fetch(`/api/v1/campaigns/${c.id}`, { method: 'DELETE', headers: jwtHeaders() });
                        deleted++;
                    }
                    resultDiv.style.display = 'block';
                    resultDiv.innerHTML = `<span style="color: var(--green);">✅ Đã xóa ${deleted} chiến dịch!</span>`;
                    loadCampaignsTable();
                }
            } catch(err) {
                resultDiv.style.display = 'block';
                resultDiv.innerHTML = `<span style="color: var(--red);">❌ ${err.message}</span>`;
            }
            btnDeleteAll.textContent = 'Xóa TẤT CẢ chiến dịch (bao gồm cả thật)';
            btnDeleteAll.disabled = false;
        });
    }

    // 5) Dynamic Campaigns Table
    const campaignsTableBody = document.getElementById('campaigns-table-body');

    const getStatusLabel = (status) => {
        const map = {
            'LIVE': '<span class="status-dot status-ok"></span> Hoạt động',
            'DEAD': '<span class="status-dot status-error"></span> Lỗi',
            'CHECKING': '<span class="status-dot status-warn"></span> Đang kiểm tra',
            'UNCHECKED': '<span class="status-dot" style="background: #94a3b8;"></span> Chưa kiểm tra'
        };
        return map[status] || status;
    };

    async function loadCampaignsTable() {
        if (!campaignsTableBody) return;
        const token = localStorage.getItem('jwt_token');
        if (!token) {
            campaignsTableBody.innerHTML = '<tr><td colspan="6" style="text-align: center; color: var(--text-tertiary); padding: 20px;">Vui lòng đăng nhập để xem danh sách.</td></tr>';
            return;
        }
        campaignsTableBody.innerHTML = '<tr><td colspan="6" style="text-align: center; padding: 20px;">⏳ Đang tải...</td></tr>';
        try {
            const res = await fetch('/api/v1/campaigns', { headers: jwtHeaders() });
            const json = await res.json();
            if (res.ok && json.data && json.data.length > 0) {
                campaignsTableBody.innerHTML = json.data.map(c => `
                    <tr>
                        <td>${c.id}</td>
                        <td>${c.name}</td>
                        <td><span class="badge-platform">${c.platform}</span></td>
                        <td>${getStatusLabel(c.linkStatus)}</td>
                        <td>${(c.clicks || 0).toLocaleString()}</td>
                        <td><button class="btn btn-ghost btn-sm" onclick="window.deleteCampaign(${c.id})" style="color: var(--red); padding: 4px 8px;" title="Xóa"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg></button></td>
                    </tr>
                `).join('');
            } else {
                campaignsTableBody.innerHTML = '<tr><td colspan="6" style="text-align: center; color: var(--text-tertiary); padding: 20px;">Chưa có chiến dịch nào. Hãy import CSV hoặc đồng bộ Shopee!</td></tr>';
            }
        } catch(err) {
            campaignsTableBody.innerHTML = `<tr><td colspan="6" style="text-align: center; color: var(--red); padding: 20px;">Lỗi tải dữ liệu: ${err.message}</td></tr>`;
        }
    }

    window.deleteCampaign = async (id) => {
        if (!confirm('Bạn có chắc muốn xóa chiến dịch #' + id + '?')) return;
        try {
            await fetch(`/api/v1/campaigns/${id}`, { method: 'DELETE', headers: jwtHeaders() });
            loadCampaignsTable();
        } catch(err) { alert('Lỗi xóa: ' + err.message); }
    };

    const btnReload = document.getElementById('btn-reload-campaigns');
    if (btnReload) btnReload.addEventListener('click', loadCampaignsTable);

    // Auto load table when user is logged in
    if (localStorage.getItem('jwt_token')) {
        loadCampaignsTable();
    }

    // Also reload table after CSV import success
    const origCsvSubmit = csvForm;
    if (origCsvSubmit) {
        const origHandler = origCsvSubmit.onsubmit;
        // Patch: after CSV success, reload table
        const oldListener = origCsvSubmit._csvPatched;
        if (!oldListener) {
            origCsvSubmit._csvPatched = true;
            const observer = new MutationObserver(() => {
                const result = document.getElementById('csv-upload-result');
                if (result && result.style.display === 'block' && result.innerHTML.includes('✅')) {
                    loadCampaignsTable();
                }
            });
            const resultEl = document.getElementById('csv-upload-result');
            if (resultEl) observer.observe(resultEl, { childList: true, subtree: true });
        }
    }

    /* ============================================
       INIT: CHECK FOR OAUTH TOKEN ON LOAD
       ============================================ */

    checkOAuthToken();

});
