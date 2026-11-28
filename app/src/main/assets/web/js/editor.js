export class SmartEditor {
    constructor() {
        this.currentPlatform = 'main';
        this.currentFile = 'view.js';
        this.lastBackupId = null;

        this.modal = document.getElementById('editorModal');
        this.title = document.getElementById('editorTargetTitle');
        this.fileSelect = document.getElementById('selectEditorFile');
        this.codeArea = document.getElementById('codeTextarea');
        this.lineNumbers = document.getElementById('lineNumbers');
        this.patchBox = document.getElementById('patchTargetBox');
        this.inputPatchTarget = document.getElementById('inputPatchTarget');
        this.statusMsg = document.getElementById('editorStatusMessage');
        this.backupTag = document.getElementById('lastBackupIdTag');

        this.bindEvents();
    }

    bindEvents() {
        // إغلاق المحرر
        document.getElementById('btnExitEditor').addEventListener('click', () => this.close());

        // تبديل الملف
        this.fileSelect.addEventListener('change', (e) => {
            this.currentFile = e.target.value;
            this.loadFileContent();
        });

        // تبديل وضع التحديث
        document.querySelectorAll('input[name="editorMode"]').forEach(radio => {
            radio.addEventListener('change', (e) => {
                const mode = e.target.value;
                if (mode === 'DESIGN_ONLY') {
                    this.fileSelect.value = 'style.css';
                    this.currentFile = 'style.css';
                    this.patchBox.style.display = 'none';
                    this.loadFileContent();
                } else if (mode === 'SMART_PATCH') {
                    this.patchBox.style.display = 'block';
                } else {
                    this.patchBox.style.display = 'none';
                }
            });
        });

        // تحديث أرقام الأسطر عند الكتابة أو التمرير
        this.codeArea.addEventListener('input', () => this.updateLineNumbers());
        this.codeArea.addEventListener('scroll', () => {
            this.lineNumbers.scrollTop = this.codeArea.scrollTop;
        });

        // زر إعادة تحميل الملف من السيرفر
        document.getElementById('btnReloadFile').addEventListener('click', () => this.loadFileContent());

        // زر حفظ وتطبيق الكود
        document.getElementById('btnApplyCodeUpdate').addEventListener('click', () => this.saveCode());

        // زر التراجع Rollback
        document.getElementById('btnRollbackAction').addEventListener('click', () => this.rollback());
    }

    open(platformId) {
        this.currentPlatform = platformId;
        this.title.textContent = platformId === 'main' ? 'تعديل كود البوابة الرئيسية' : `تعديل منصة: ${platformId}`;
        
        // تعديل خيارات الملفات بناء على نوع المنصة
        if (platformId === 'main') {
            this.fileSelect.innerHTML = `
                <option value="index.html">index.html (الهيكل)</option>
                <option value="css/style.css">css/style.css (التصميم العام)</option>
                <option value="js/app.js">js/app.js (محرك البوابة)</option>
            `;
            this.currentFile = 'index.html';
        } else {
            this.fileSelect.innerHTML = `
                <option value="view.js">view.js (منطق البرمجة)</option>
                <option value="style.css">style.css (التصميم)</option>
                <option value="manifest.json">manifest.json (البيانات)</option>
            `;
            this.currentFile = 'view.js';
        }

        this.modal.style.display = 'flex';
        this.loadFileContent();
    }

    close() {
        this.modal.style.display = 'none';
    }

    // جلب محتوى الملف من السيرفر
    async loadFileContent() {
        this.setStatus('جاري قراءة الكود من الهاتف...', 'loading');
        try {
            const res = await fetch(`/api/code/read?platform=${this.currentPlatform}&file=${this.currentFile}`);
            const data = await res.json();

            if (data.success) {
                this.codeArea.value = data.content;
                this.updateLineNumbers();
                this.setStatus('تم تحميل الكود بنجاح', 'success');
            } else {
                this.codeArea.value = '';
                this.setStatus(data.error || 'فشل في قراءة الملف', 'error');
            }
        } catch (err) {
            this.setStatus(`خطأ اتصال: ${err.message}`, 'error');
        }
    }

    // حفظ وتطبيق الكود
    async saveCode() {
        const mode = document.querySelector('input[name="editorMode"]:checked').value;
        const content = this.codeArea.value;
        const patchTarget = this.inputPatchTarget.value.trim();

        if (!content && mode !== 'SMART_PATCH') {
            this.showToast('لا يمكن حفظ ملف فارغ!', 'error');
            return;
        }

        this.setStatus('جاري حفظ وتطبيق التحديث على السيرفر...', 'loading');

        try {
            const res = await fetch('/api/code/update', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    platformId: this.currentPlatform,
                    fileName: this.currentFile,
                    mode: mode,
                    content: content,
                    patchTarget: patchTarget || null
                })
            });

            const data = await res.json();

            if (data.success) {
                this.setStatus(data.message, 'success');
                this.showToast(data.message, 'success');

                if (data.backupId) {
                    this.lastBackupId = data.backupId;
                    this.backupTag.textContent = `النسخة: ${data.backupId}`;
                    this.backupTag.style.display = 'inline-block';
                }

                // تنفيذ التحديث الحي (Hot Reload)
                this.applyHotReload(mode);
            } else {
                this.setStatus(data.message, 'error');
                this.showToast(data.message, 'error');
            }
        } catch (err) {
            this.setStatus(`فشل الحفظ: ${err.message}`, 'error');
            this.showToast(`خطأ: ${err.message}`, 'error');
        }
    }

    // التراجع عن التعديل واسترجاع النسخة السابقة
    async rollback() {
        if (!this.lastBackupId) {
            this.showToast('لا توجد نسخة احتياطية سابقة متاحة في الجلسة الحالية', 'error');
            return;
        }

        if (!confirm('هل تريد بالتأكيد التراجع عن آخر تعديل واستعادة النسخة السابقة؟')) {
            return;
        }

        this.setStatus('جاري التراجع واستعادة النسخة...', 'loading');

        try {
            const res = await fetch('/api/code/rollback', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    platformId: this.currentPlatform,
                    fileName: this.currentFile,
                    backupId: this.lastBackupId
                })
            });

            const data = await res.json();
            if (data.success) {
                this.showToast('تم التراجع بنجاح!', 'success');
                this.loadFileContent();
                this.applyHotReload('FULL_REPLACE');
            } else {
                this.showToast(data.error || 'فشل التراجع', 'error');
            }
        } catch (err) {
            this.showToast(`خطأ أثناء التراجع: ${err.message}`, 'error');
        }
    }

    // التحديث الحي المباشر في المتصفح دون إعادة تحميل الصفحة
    applyHotReload(mode) {
        if (this.currentFile.endsWith('.css') || mode === 'DESIGN_ONLY') {
            // تحديث ملف الـ CSS المرفق فوراً
            const links = document.querySelectorAll('link[rel="stylesheet"]');
            links.forEach(link => {
                if (link.href.includes(this.currentFile) || (this.currentPlatform !== 'main' && link.id.includes(this.currentPlatform))) {
                    const cleanHref = link.href.split('?')[0];
                    link.href = `${cleanHref}?reload=${Date.now()}`;
                }
            });
            this.showToast('تم تطبيق التصميم الجديد حياً (Hot CSS Applied)', 'success');
        } else if (window.portalApp && window.portalApp.activePlatform && window.portalApp.activePlatform.id === this.currentPlatform) {
            // إعادة إطلاق المنصة النشطة لتشغيل منطق الـ JS الجديد
            window.portalApp.launchPlatform(this.currentPlatform);
            this.showToast('تم تحديث المنصة النشطة حياً (Hot Reloaded)', 'success');
        }
    }

    updateLineNumbers() {
        const lines = this.codeArea.value.split('\n').length;
        this.lineNumbers.innerHTML = Array.from({ length: lines }, (_, i) => i + 1).join('<br>');
    }

    setStatus(text, type = 'idle') {
        this.statusMsg.textContent = text;
        this.statusMsg.className = `status-${type}`;
    }

    showToast(message, type = 'success') {
        const container = document.getElementById('toastContainer');
        const toast = document.createElement('div');
        toast.className = `toast ${type}`;
        toast.innerHTML = `
            <span>${type === 'success' ? '✅' : '❌'}</span>
            <span>${message}</span>
        `;
        container.appendChild(toast);
        setTimeout(() => toast.remove(), 4000);
    }
}