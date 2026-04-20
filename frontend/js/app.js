/**
 * GUARDLINK SPA Logic
 * Handles state switching, animations, and interactions.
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
    
    // CTA & Login Buttons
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
    const chartCanvas = document.getElementById('chart-canvas');
    const chartLabels = document.getElementById('chart-labels');
    
    // Create Sidebar Mobile Backdrop
    const sidebarBackdrop = document.createElement('div');
    sidebarBackdrop.className = 'sidebar-backdrop';
    if(dashboardPage) {
        dashboardPage.appendChild(sidebarBackdrop);
    }
    
    /* ============================================
       STATE SWITCHING (SPA LOGIC)
       ============================================ */
    
    // 1. Show Login Modal
    const showLoginModal = (e) => {
        if(e) e.preventDefault();
        landingPage.classList.add('dimmed');
        loginOverlay.classList.add('active');
        // Close mobile nav if open
        mobileNavOverlay.classList.remove('active');
    };
    
    // 2. Hide Login Modal
    const hideLoginModal = () => {
        landingPage.classList.remove('dimmed');
        loginOverlay.classList.remove('active');
    };
    
    // 3. Switch to Dashboard (Simulated Login)
    const loginToDashboard = (e) => {
        if(e) e.preventDefault();
        
        // Change button state to loading
        const btn = document.getElementById('btn-login-submit');
        const googleBtn = document.getElementById('btn-login-google');
        const originalText = e.target === googleBtn ? googleBtn.innerHTML : btn.textContent;
        
        if (e.target.id === 'login-form' || e.target.id === 'btn-login-submit') {
            btn.innerHTML = '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" class="spin"><line x1="12" y1="2" x2="12" y2="6"/><line x1="12" y1="18" x2="12" y2="22"/><line x1="4.93" y1="4.93" x2="7.76" y2="7.76"/><line x1="16.24" y1="16.24" x2="19.07" y2="19.07"/><line x1="2" y1="12" x2="6" y2="12"/><line x1="18" y1="12" x2="22" y2="12"/><line x1="4.93" y1="19.07" x2="7.76" y2="16.24"/><line x1="16.24" y1="7.76" x2="19.07" y2="4.93"/></svg> Đang xử lý...';
            btn.style.opacity = '0.8';
        } else {
            googleBtn.innerHTML = 'Đang xác thực...';
            googleBtn.style.opacity = '0.8';
        }
        
        // Add a simple spin CSS class dynamically for the loading icon
        if (!document.getElementById('spin-style')) {
            const style = document.createElement('style');
            style.id = 'spin-style';
            style.innerHTML = `@keyframes spin { 100% { transform: rotate(360deg); } } .spin { animation: spin 1s linear infinite; }`;
            document.head.appendChild(style);
        }
    
        // Simulate network request
        setTimeout(() => {
            // Fade out Landing and Login
            landingPage.classList.add('hidden');
            loginOverlay.classList.remove('active');
            
            // Restore button state
            if (e.target.id === 'login-form') {
                 btn.textContent = 'Đăng nhập';
                 btn.style.opacity = '1';
            } else {
                 googleBtn.innerHTML = originalText;
                 googleBtn.style.opacity = '1';
            }
            
            // Show Dashboard
            dashboardPage.classList.add('active');
            window.scrollTo(0, 0);
            
            // Render chart data since it's now visible
            renderChart();
        }, 800);
    };
    
    // 4. Logout
    const logout = () => {
        dashboardPage.classList.remove('active');
        
        setTimeout(() => {
            landingPage.classList.remove('hidden');
            landingPage.classList.remove('dimmed');
            window.scrollTo(0, 0);
            
            // Reset Sidebar if mobile
            sidebar.classList.remove('open');
            sidebarBackdrop.classList.remove('active');
        }, 300);
    };
    
    // Attach Event Listeners for Authentication Flow
    if(btnLoginHeader) btnLoginHeader.addEventListener('click', showLoginModal);
    if(btnLoginMobile) btnLoginMobile.addEventListener('click', showLoginModal);
    if(btnCtaHero) btnCtaHero.addEventListener('click', showLoginModal);
    if(btnCtaPricing) btnCtaPricing.addEventListener('click', showLoginModal);
    
    if(btnLoginClose) btnLoginClose.addEventListener('click', hideLoginModal);
    
    if(loginForm) loginForm.addEventListener('submit', loginToDashboard);
    if(btnLoginGoogle) btnLoginGoogle.addEventListener('click', loginToDashboard);
    
    if(btnLogout) btnLogout.addEventListener('click', logout);
    
    // Close modal on escape key or clicking outside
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
    
    /* ============================================
       LANDING PAGE INTERACTIONS
       ============================================ */
    
    // Header Scroll Effect
    window.addEventListener('scroll', () => {
        if (window.scrollY > 20) {
            mainHeader.classList.add('scrolled');
        } else {
            mainHeader.classList.remove('scrolled');
        }
    });
    
    // Mobile Nav Toggle
    if(hamburgerBtn) {
        hamburgerBtn.addEventListener('click', () => {
            mobileNavOverlay.classList.toggle('active');
        });
    }
    
    if(mobileNavOverlay) {
        mobileNavOverlay.addEventListener('click', (e) => {
            if (e.target === mobileNavOverlay) {
                mobileNavOverlay.classList.remove('active');
            }
        });
    }
    
    // Smooth Scrolling for Nav Links
    document.querySelectorAll('a[href^="#"]').forEach(anchor => {
        anchor.addEventListener('click', function (e) {
            if(this.getAttribute('href') === '#') return;
            e.preventDefault();
            mobileNavOverlay.classList.remove('active');
            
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
    
    // Intersection Observer for Scroll Animations
    const observerOptions = {
        root: null,
        rootMargin: '0px',
        threshold: 0.15
    };
    
    const observer = new IntersectionObserver((entries, observer) => {
        entries.forEach(entry => {
            if (entry.isIntersecting) {
                entry.target.classList.add('visible');
                // Optional: Stop observing once animated
                // observer.unobserve(entry.target);
            }
        });
    }, observerOptions);
    
    document.querySelectorAll('.animate-on-scroll').forEach(element => {
        observer.observe(element);
    });
    
    /* ============================================
       DASHBOARD LOGIC
       ============================================ */
    
    // Sidebar Mobile Toggle
    if(sidebarToggle) {
        sidebarToggle.addEventListener('click', () => {
            sidebar.classList.add('open');
            sidebarBackdrop.classList.add('active');
        });
    }
    
    sidebarBackdrop.addEventListener('click', () => {
        sidebar.classList.remove('open');
        sidebarBackdrop.classList.remove('active');
    });
    
    // Sidebar Active State Switching
    const sidebarLinks = document.querySelectorAll('.sidebar-link');
    sidebarLinks.forEach(link => {
        link.addEventListener('click', (e) => {
            e.preventDefault();
            // Remove active from all
            sidebarLinks.forEach(l => l.classList.remove('active'));
            // Add active to clicked
            link.classList.add('active');
            
            // On mobile, close sidebar after clicking
            if(window.innerWidth <= 768) {
                sidebar.classList.remove('open');
                sidebarBackdrop.classList.remove('active');
            }
            
            // Optional: You could switch content here based on data-page attribute
            // const page = link.getAttribute('data-page');
            // switchPage(page);
        });
    });
    
    // Chart Rendering Function (Simple DOM based Bar Chart)
    const renderChart = () => {
        if(!chartCanvas || !chartLabels || chartCanvas.innerHTML.trim() !== '') return;
        
        // Dummy data for 7 days
        const days = ['T2', 'T3', 'T4', 'T5', 'T6', 'T7', 'CN'];
        const clickData = [65, 80, 55, 90, 75, 110, 85]; // Relative heights %
        const revData = [40, 60, 45, 75, 60, 95, 70]; // Relative heights %
        
        chartCanvas.innerHTML = '';
        chartLabels.innerHTML = '';
        
        days.forEach((day, index) => {
            // Create Label
            const labelEl = document.createElement('div');
            labelEl.className = 'chart-label';
            labelEl.textContent = day;
            chartLabels.appendChild(labelEl);
            
            // Create Bar Group
            const groupEl = document.createElement('div');
            groupEl.className = 'chart-bar-group';
            
            // Clicks Bar
            const clickBar = document.createElement('div');
            clickBar.className = 'chart-bar bar-clicks';
            clickBar.title = 'Clicks';
            
            // Revenue Bar
            const revBar = document.createElement('div');
            revBar.className = 'chart-bar bar-revenue';
            revBar.title = 'Revenue';
            
            groupEl.appendChild(clickBar);
            groupEl.appendChild(revBar);
            chartCanvas.appendChild(groupEl);
            
            // Animate after a small delay
            setTimeout(() => {
                clickBar.style.height = clickData[index] + '%';
                revBar.style.height = revData[index] + '%';
            }, 100 + (index * 100)); // Staggered animation
        });
    };
    
});
