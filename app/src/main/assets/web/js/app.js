import { SmartEditor } from './editor.js';

// تعريف بيانات المنصات الـ 7 الافتراضية
export const PLATFORMS_MANIFEST = [
    {
        id: 'kazookaflix',
        name: 'KazookaFlix',
        icon: '🎬',
        desc: 'منصة الوسائط والأفلام والمسلسلات مع مشغل سينمائي واستيراد حزم ZIP.',
        entry: 'platforms/kazookaflix/view.js'
    },
    {
        id: 'filemanager',
        name: 'مدير الملفات (File Manager)',
        icon: '📁',
        desc: 'تصفح وإدارة وإنشاء وحذف ملفات الهاتف مباشرة عن بُعد.',
        entry: 'platforms/filemanager/view.js'
    },
    {
        id: 'mediacenter',
        name: 'مركز الوسائط (Media Center)',
        icon: '🖼️',
        desc: 'معرض الصور والموسيقى مع مشغل صوت وفيديو خفيف وسريع.',
        entry: 'platforms/mediacenter/view.js'
    },
    {
        id: 'transfer',
        name: 'مركز النقل السريع (Transfer Center)',
        icon: '⚡',
        desc: 'مشاركة ونقل الملفات الضخمة بين الهاتف والكمبيوتر بضغطة زر.',
        entry: 'platforms/transfer/view.js'
    },
    {
        id: 'vault',
        name: 'الخزنة المشفرة (Secure Vault)',
        icon: '🔐',
        desc: 'تخزين المستندات والملفات الحساسة مع قفل PIN وتشفير موضعي.',
        entry: 'platforms/vault/view.js'
    },
    {
        id: 'notes',
        name: 'المفكرة والمستندات (Notes & Docs)',
        icon: '📝',
        desc: 'تدوين الملاحظات وقوائم المهام ومزامنتها بين كل أجهزة المنزل.',
        entry: 'platforms/notes/view.js'
    },
    {
        id: 'netmonitor',
        name: 'مراقب الشبكة (Network Monitor)',
        icon: '📡',
        desc: 'فحص جميع الأجهزة المتصلة وعناوين IP مع سجل الأمان الحي.',
        entry: 'platforms/netmonitor/view.js'
    }
];

class PortalApp {
    constructor() {
        this.ws = null;
        this.activePlatform = null;
        this.editor = new SmartEditor();
    }

    init() {
        this.renderPlatforms();
        this.setupWebSocket();
        this.setupEventListeners();
    }

    // عرض كروت المنصات السبعة
    renderPlatforms() {
        const container = document.getElementById('platformsContainer');
        container.innerHTML = '';

        PLATFORMS_MANIFEST.forEach(platform => {
            const card = document.createElement('div');
            card.className = 'platform-card';
            card.innerHTML = `
                <div class="platform-card-header">
                    <div class="platform-icon-box">${platform.icon}</div>
                    <div class="platform-meta">
                        <h3>${platform.name}</h3>
                        <p>${platform.desc}</p>
                    </div>
                </div>
                <div class="platform-card-footer">
                    <button class="btn btn-primary btn-sm btn-launch" data-id="${platform.id}" style="flex: 1;">
                        <span>🚀</span> تشغيل المنصة
                    </button>
                    <button class="btn btn-secondary btn-sm btn-edit-code" data-id="${platform.id}" title="تعديل كود المنصة">
                        <span>🛠️</span> Edit Code
                    </button>
                </div>
            `;
            container.appendChild(card);
        });
    }

    // ربط الأحداث العامة
    setupEventListeners() {
        // تشغيل المنصات
        document.getElementById('platformsContainer').addEventListener('click', (e) => {
            const launchBtn = e.target.closest('.btn-launch');
            const editBtn = e.target.closest('.btn-edit-code');

            if (launchBtn) {
                const pId = launchBtn.dataset.id;
                this.launchPlatform(pId);
            } else if (editBtn) {
                const pId = editBtn.dataset.id;
                this.editor.open(pId);
            }
        });

        // زر تعديل كود البوابة الرئيسية
        document.getElementById('btnEditPortalCode').addEventListener('click', () => {
            this.editor.open('main');
        });

        // زر تعديل كود المنصة المفتوحة حالياً
        document.getElementById('btnEditCurrentStageCode').addEventListener('click', () => {
            if (this.activePlatform) {
                this.editor.open(this.activePlatform.id);
            }
        });

        // إغلاق المنصة النشطة
        document.getElementById('btnCloseStage').addEventListener('click', () => {
            document.getElementById('platformStageWrapper').style.display = 'none';
            document.getElementById('stageMountPoint').innerHTML = '';
            this.activePlatform = null;
        });
    }

    // إطلاق المنصة داخل المسرح المدمج
    async launchPlatform(platformId) {
        const platform = PLATFORMS_MANIFEST.find(p => p.id === platformId);
        if (!platform) return;

        this.activePlatform = platform;
        const stageWrapper = document.getElementById('platformStageWrapper');
        const stageMount = document.getElementById('stageMountPoint');
        const stageTitle = document.getElementById('currentStageTitle');

        stageTitle.textContent = `${platform.icon} ${platform.name}`;
        stageWrapper.style.display = 'block';
        stageMount.innerHTML = '<div style="text-align: center; padding: 2rem;">جاري تحميل مكونات المنصة...</div>';

        // التمرير إلى المسرح
        stageWrapper.scrollIntoView({ behavior: 'smooth' });

        try {
            // تحميل ملف CSS المنصة ديناميكياً
            const cssId = `css-platform-${platform.id}`;
            let linkEl = document.getElementById(cssId);
            if (!linkEl) {
                linkEl = document.createElement('link');
                linkEl.id = cssId;
                linkEl.rel = 'stylesheet';
                linkEl.href = `platforms/${platform.id}/style.css?v=${Date.now()}`;
                document.head.appendChild(linkEl);
            }

            // تحميل كود المنصة Module ديناميكياً مع منع التخزين المؤقت (Cache Busting)
            const module = await import(`../platforms/${platform.id}/view.js?t=${Date.now()}`);
            stageMount.innerHTML = '';
            if (module && typeof module.initPlatform === 'function') {
                module.initPlatform(stageMount);
            } else {
                stageMount.innerHTML = `<p class="error-text">الملف view.js لا يحتوي على دالة التصدير initPlatform</p>`;
            }
        } catch (err) {
            console.error(err);
            stageMount.innerHTML = `<div class="error-box">حدث خطأ أثناء تحميل المنصة: ${err.message}</div>`;
        }
    }

    // الاتصال الحي بـ WebSocket
    setupWebSocket() {
        const host = window.location.host;
        const wsProtocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
        const wsUrl = `${wsProtocol}//${host}/ws/dashboard`;

        this.ws = new WebSocket(wsUrl);

        this.ws.onopen = () => {
            const badge = document.getElementById('serverStatusBadge');
            badge.textContent = 'متصل بالسيرفر';
            badge.style.color = 'var(--success)';
        };

        this.ws.onmessage = (event) => {
            try {
                const data = JSON.parse(event.data);
                this.updateTelemetryUI(data);
            } catch (err) {
                console.error("خطأ في فك حزمة القياسات:", err);
            }
        };

        this.ws.onclose = () => {
            const badge = document.getElementById('serverStatusBadge');
            badge.textContent = 'انقطع الاتصال';
            badge.style.color = 'var(--danger)';
            // إعادة محاولة الاتصال بعد 3 ثوانٍ
            setTimeout(() => this.setupWebSocket(), 3000);
        };
    }

    // تحديث بيانات القياس في الواجهة
    updateTelemetryUI(data) {
        // الجلسات
        document.getElementById('valActiveSessions').textContent = data.activeSessions || '1';

        // الذاكرة
        const ramPercent = data.ramUsagePercent || '0';
        document.getElementById('valRamPercent').textContent = `${ramPercent}%`;
        document.getElementById('valRamText').textContent = `${data.usedRamMb} / ${data.totalRamMb} MB`;
        document.getElementById('barRamFill').style.width = `${ramPercent}%`;

        // التخزين
        const storagePercent = data.storageUsagePercent || '0';
        document.getElementById('valStoragePercent').textContent = `${storagePercent}%`;
        document.getElementById('valStorageText').textContent = `${data.freeStorageGb} GB متوفرة`;
        document.getElementById('barStorageFill').style.width = `${storagePercent}%`;

        // مدة التشغيل
        const totalSec = parseInt(data.uptimeSeconds, 10) || 0;
        const hrs = String(Math.floor(totalSec / 3600)).padStart(2, '0');
        const mins = String(Math.floor((totalSec % 3600) / 60)).padStart(2, '0');
        const secs = String(totalSec % 60).padStart(2, '0');
        document.getElementById('valUptime').textContent = `${hrs}:${mins}:${secs}`;

        // قائمة الأجهزة المتصلة
        const ipsContainer = document.getElementById('connectedIpsList');
        if (data.connectedIps && Array.isArray(data.connectedIps)) {
            ipsContainer.innerHTML = '';
            data.connectedIps.forEach(ip => {
                const li = document.createElement('li');
                li.className = 'client-item-pill';
                li.innerHTML = `<span>💻</span> <strong>${ip}</strong>`;
                ipsContainer.appendChild(li);
            });
            if (data.connectedIps.length > 0) {
                document.getElementById('clientIpDisplay').textContent = data.connectedIps[0];
            }
        }
    }
}

// تشغيل البوابة بمجرد اكتمال تحميل المستند
document.addEventListener('DOMContentLoaded', () => {
    window.portalApp = new PortalApp();
    window.portalApp.init();
});