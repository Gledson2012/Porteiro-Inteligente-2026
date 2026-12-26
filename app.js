// State store for in-browser interactive simulator
const appState = {
    resident: {
        name: "Gledson Crist",
        apt: "42",
        block: "B",
        phone: "11999999999",
        condo: "Residencial Parque",
        isOffline: false,
        offlineMessage: "Ausente até as 18h. Deixar encomendas com o Sr. José (Ap 41)."
    },
    currentFilter: 'all',
    searchQuery: '',
    visitors: [
        { id: 1, name: "Carlos Lima", role: "Entrega Mercado Livre", apt: "42", plate: "BRA2E19", time: "14:30", relative: "Há 12 min", status: "active", checkoutTime: null },
        { id: 2, name: "Maria Souza", role: "Visita Familiar", apt: "15", plate: "RIO1K23", time: "11:10", relative: "Há 3h", status: "completed", checkoutTime: "12:40" },
        { id: 3, name: "José Silva", role: "Prestador Enel", apt: "04", plate: "FLR9A88", time: "08:45", relative: "Há 5h", status: "completed", checkoutTime: "09:30" },
        { id: 4, name: "Ana Beatriz Rocha", role: "Convidada", apt: "42", plate: "", time: "08:15", relative: "Há 6h", status: "completed", checkoutTime: "10:00" }
    ],
    phoneQrInstance: null,
    sheetQrInstance: null,
    currentSimulatorQrUrl: '',
    currentSheetQrUrl: ''
};

// Chave pública RSA-2048 (SPKI/DER Base64) idêntica à embutida em OfflineCryptoHelper.kt.
// Não é um segredo: apenas o backend com QR_PRIVATE_KEY pode decifrar o envelope v2.
const QR_PUBLIC_KEY_DER_BASE64 =
    "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAsH+osIhBriqe0J4RqBrLuTASa3omb9iy9KWq/rbjLRaaG3EBxyydmLokEsIy3hS6YFn16lDTRKOcBVeSIqVtw6X3IWlzfHj5xnsE+eQ5lOaY9YGg4A69PBENuG9uUEKaHwPUCij8P0oERURZ90tihm/zbLoUEV75Qc41w/vFzAdWgCfSKv8aTfKCLypdfqFl2wCLtV0g7Vx89s9EI3e0RGKeTyJQSCr2LdCAH7LIjjZcYdtdxInjb18MupNrpcM93AVVVn0r2Sp7IAcDj5qOLz2lkf8zU6OpOZ/xU0Qg9yzXTvaNjz8tNZleAldIAm2253E0WtwLDxd7QvHOTY/4vwIDAQAB";
const DEFAULT_PUBLIC_ORIGIN = "https://porteiro-inteligente-2026.vercel.app";
const CSV_FORMULA_PREFIXES = new Set(['=', '+', '-', '@', '\t', '\r']);
let cachedRsaPublicKeyPromise = null;
let phoneQrRenderSeq = 0;
let sheetQrRenderSeq = 0;

function getPublicScanBase() {
    if (typeof window !== 'undefined' && window.location && /^https?:$/i.test(window.location.protocol)) {
        return `${window.location.origin}/scan/`;
    }
    return `${DEFAULT_PUBLIC_ORIGIN}/scan/`;
}

function base64UrlEncodeBytes(bytes) {
    let binary = '';
    for (let i = 0; i < bytes.length; i++) {
        binary += String.fromCharCode(bytes[i]);
    }
    return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

function importQrRsaPublicKey() {
    if (!cachedRsaPublicKeyPromise) {
        const binaryDer = atob(QR_PUBLIC_KEY_DER_BASE64);
        const derBytes = new Uint8Array(binaryDer.length);
        for (let i = 0; i < binaryDer.length; i++) {
            derBytes[i] = binaryDer.charCodeAt(i);
        }
        cachedRsaPublicKeyPromise = window.crypto.subtle.importKey(
            'spki',
            derBytes.buffer,
            { name: 'RSA-OAEP', hash: 'SHA-256' },
            false,
            ['encrypt']
        );
    }
    return cachedRsaPublicKeyPromise;
}

async function buildHybridQrV2Url({ ownerId = 1, phone, name, isOffline = false, offlineMessage = '' }) {
    if (typeof window === 'undefined' || !window.crypto || !window.crypto.subtle) {
        return null;
    }
    try {
        const publicKey = await importQrRsaPublicKey();
        const aesRawKey = window.crypto.getRandomValues(new Uint8Array(32));
        const iv = window.crypto.getRandomValues(new Uint8Array(12));
        const aesKey = await window.crypto.subtle.importKey(
            'raw',
            aesRawKey,
            { name: 'AES-GCM' },
            false,
            ['encrypt']
        );
        const payloadJson = JSON.stringify({
            i: ownerId,
            p: String(phone || ''),
            n: String(name || '').slice(0, 128),
            o: isOffline ? 1 : 0,
            m: String(offlineMessage || '').slice(0, 1000)
        });
        const plainBytes = new TextEncoder().encode(payloadJson);
        const ciphertextWithTag = new Uint8Array(
            await window.crypto.subtle.encrypt({ name: 'AES-GCM', iv, tagLength: 128 }, aesKey, plainBytes)
        );
        const encryptedKey = new Uint8Array(
            await window.crypto.subtle.encrypt({ name: 'RSA-OAEP' }, publicKey, aesRawKey)
        );
        const envelope = [
            'v2',
            String(ownerId),
            base64UrlEncodeBytes(encryptedKey),
            base64UrlEncodeBytes(iv),
            base64UrlEncodeBytes(ciphertextWithTag)
        ].join('.');
        return `${getPublicScanBase()}${envelope}`;
    } catch (_) {
        return null;
    }
}

function buildDirectWhatsAppUrl({ phone, name, condo, unitLabel }) {
    const cleanPhone = formatBrazilWhatsAppPhone(phone);
    const message = encodeURIComponent(`Olá ${name}, estou na portaria do ${condo} para entrega em ${unitLabel}.`);
    return `https://wa.me/${cleanPhone}?text=${message}`;
}

function fitQrNodesToBox(target) {
    if (!target) return;
    target.querySelectorAll('img, canvas').forEach(node => {
        node.style.width = '100%';
        node.style.height = '100%';
        node.style.objectFit = 'contain';
    });
}

function escapeCsvCell(rawValue) {
    const str = String(rawValue ?? '');
    const neutralized = (str.length > 0 && CSV_FORMULA_PREFIXES.has(str[0]))
        ? `'${str}`
        : str;
    return `"${neutralized.replace(/"/g, '""')}"`;
}

// Escapa qualquer valor dinâmico antes de inseri-lo via innerHTML.
// Os campos do simulador são editáveis pelo visitante da página.
function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, character => ({
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
    }[character]));
}

// Initialize clock and QR codes on load
window.addEventListener('DOMContentLoaded', () => {
    updateLiveClock();
    updateHomeGreeting();
    setInterval(updateLiveClock, 30000);
    renderPhoneQrCode();
    renderSheetQrCode();
    renderVisitorsList();
    renderHomeRecentVisits();
    updateMetrics();
});

// Dynamic Island 2026 Controller
function showDynamicIsland(message, icon = "⚡") {
    const island = document.getElementById('dynamic-island');
    const content = document.getElementById('dynamic-island-content');
    if (!island || !content) return;

    content.innerHTML = `<span>${escapeHtml(icon)}</span> <span>${escapeHtml(message)}</span>`;
    island.classList.add('island-expanded');

    clearTimeout(window._islandTimer);
    window._islandTimer = setTimeout(() => {
        island.classList.remove('island-expanded');
    }, 3800);
}

// Phone Dark/Light Theme Toggle
function togglePhoneTheme() {
    const screen = document.querySelector('.phone-screen');
    const toggleBtn = document.getElementById('phone-theme-toggle');
    if (!screen) return;

    const isLight = screen.classList.toggle('light-mode');
    if (toggleBtn) {
        toggleBtn.textContent = isLight ? '☀️' : '🌙';
        toggleBtn.title = isLight ? 'Alternar para Modo Escuro' : 'Alternar para Modo Claro';
    }
    showDynamicIsland(isLight ? "Tema Claro Ativado" : "Tema Escuro OLED Ativado", isLight ? "☀️" : "🌙");
    playAudioBeep(650, 0.08);
}

// Search visitors inside simulator
function onSearchVisitsLive(query) {
    appState.searchQuery = (query || '').trim().toLowerCase();
    const clearBtn = document.getElementById('phone-search-clear');
    if (clearBtn) clearBtn.style.display = appState.searchQuery ? 'block' : 'none';
    renderVisitorsList();
}

function clearSearchVisits() {
    const input = document.getElementById('phone-search-input');
    if (input) input.value = '';
    onSearchVisitsLive('');
}

// Digital Clock & Dynamic Greeting
function updateLiveClock() {
    const now = new Date();
    const hours = String(now.getHours()).padStart(2, '0');
    const minutes = String(now.getMinutes()).padStart(2, '0');
    const clockEl = document.getElementById('live-phone-clock');
    if (clockEl) clockEl.textContent = `${hours}:${minutes}`;
    updateHomeGreeting();
}

function updateHomeGreeting() {
    const greetingEl = document.getElementById('home-greeting-text');
    if (!greetingEl) return;
    const hour = new Date().getHours();
    let greeting = "Boa noite";
    if (hour >= 0 && hour < 6) greeting = "Boa madrugada";
    else if (hour >= 6 && hour < 12) greeting = "Bom dia";
    else if (hour >= 12 && hour < 18) greeting = "Boa tarde";
    const firstName = (appState.resident.name || 'Morador').split(' ')[0];
    greetingEl.textContent = `${greeting}, ${firstName}`;
}

// Render Home Screen Recent Visits Feed
function renderHomeRecentVisits() {
    const listEl = document.getElementById('home-recent-visits');
    if (!listEl) return;
    listEl.innerHTML = '';

    const recent = appState.visitors.slice(0, 3);
    if (recent.length === 0) {
        listEl.innerHTML = `
            <div style="text-align: center; padding: 18px 10px; color: var(--text-muted); font-size: 10px; background: rgba(255,255,255,0.02); border-radius: 10px; border: 1px dashed rgba(255,255,255,0.08);">
                <span style="font-size: 18px; display: block; margin-bottom: 4px;">🛡️</span>
                <span style="font-weight: 700; color: white;">Portaria Limpa</span>
                <div style="font-size: 8.5px; margin-top: 2px;">Nenhuma visita pendente no momento</div>
            </div>
        `;
        return;
    }

    recent.forEach(v => {
        const item = document.createElement('div');
        item.className = 'phone-list-item';
        item.style.padding = '8px 10px';
        
        const initials = v.name.split(' ').map(n => n[0]).join('').slice(0, 2).toUpperCase();
        const isActive = v.status === 'active';
        const statusBadge = isActive 
            ? `<span class="badge-status badge-active">No Prédio</span>` 
            : `<span class="badge-status badge-out">Saída ${escapeHtml(v.checkoutTime || '')}</span>`;

        const plateBadge = v.plate 
            ? `<div class="plate-mercosul-mini" title="Placa do Veículo (Mercosul)">
                 <span class="plate-mercosul-header">BRASIL</span>
                 <span class="plate-mercosul-code">${escapeHtml(v.plate)}</span>
               </div>`
            : '';

        const actionBtn = isActive
            ? `<button class="btn-phone-action" data-action="registerExit" data-arg="${Number(v.id)}" title="Registrar saída imediata">Saída</button>`
            : `<span style="font-size: 8px; color: var(--text-muted);">${escapeHtml(v.time)}</span>`;

        item.innerHTML = `
            <div class="phone-list-avatar" style="width: 28px; height: 28px; font-size: 10px;">${escapeHtml(initials)}</div>
            <div style="flex: 1; min-width: 0;">
                <div style="display: flex; align-items: center; justify-content: space-between; gap: 4px;">
                    <span style="font-weight: 800; color: white; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; font-size: 10.5px;">${escapeHtml(v.name)}</span>
                    <span style="font-size: 8.5px; color: var(--primary); font-weight: 700;">Ap ${escapeHtml(v.apt)}</span>
                </div>
                <div style="display: flex; align-items: center; gap: 6px; margin-top: 2px;">
                    ${statusBadge}
                    ${plateBadge}
                    <span style="font-size: 8px; color: var(--text-muted); overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">${escapeHtml(v.role)}</span>
                </div>
            </div>
            ${actionBtn}
        `;
        listEl.appendChild(item);
    });
}

// Quick Navigation Helpers
function goToHistoryWithFilter(filter) {
    changeScreen('history');
    filterVisits(filter);
    playAudioBeep(700, 0.08);
}

function quickFilterPlates() {
    changeScreen('history');
    filterVisits('plates');
    showDynamicIsland("Filtro: Veículos & Placas Mercosul 🚗", "🚗");
    playAudioBeep(650, 0.1);
}

function toggleOfflineFromHome() {
    toggleOfflineMock();
    updateHomePortariaStatus();
}

function updateHomePortariaStatus() {
    const statusEl = document.getElementById('home-portaria-status');
    const iconEl = document.getElementById('home-icon-offline');
    const labelEl = document.getElementById('home-label-offline');
    if (!statusEl) return;

    if (appState.resident.isOffline) {
        statusEl.innerHTML = `<span style="width: 5px; height: 5px; background: #EF4444; border-radius: 50%; box-shadow: 0 0 5px #EF4444;"></span> MODO AUSENTE`;
        statusEl.style.color = '#EF4444';
        if (iconEl) iconEl.textContent = '🔕';
        if (labelEl) labelEl.textContent = 'Ausente';
    } else {
        statusEl.innerHTML = `<span style="width: 5px; height: 5px; background: #34D399; border-radius: 50%; box-shadow: 0 0 5px #34D399;"></span> PORTARIA OPERACIONAL`;
        statusEl.style.color = '#34D399';
        if (iconEl) iconEl.textContent = '🔔';
        if (labelEl) labelEl.textContent = 'Portaria';
    }
}

// Change Simulator Screen Tabs
function changeScreen(screenId) {
    document.querySelectorAll('.screen-content').forEach(s => s.classList.remove('active'));
    document.querySelectorAll('.phone-nav-btn').forEach(b => b.classList.remove('active'));

    const targetScreen = document.getElementById('screen-' + screenId);
    const targetBtn = document.getElementById('nav-' + screenId);
    if (targetScreen) targetScreen.classList.add('active');
    if (targetBtn) targetBtn.classList.add('active');
}

function renderQrUnavailable(target) {
    if (!target) return;
    target.innerHTML = `<div style="display:flex;align-items:center;justify-content:center;width:100%;height:100%;padding:8px;text-align:center;font-size:10px;color:#475569;background:#f8fafc;border-radius:6px;">QR indisponível</div>`;
}

function formatBrazilWhatsAppPhone(rawPhone) {
    const digits = String(rawPhone || '').replace(/\D/g, '');
    if (!digits) return '';
    return digits.length <= 11 ? `55${digits}` : digits;
}

// Generate QR code for the phone simulator (Home & Profile screens)
async function renderPhoneQrCode() {
    const seq = ++phoneQrRenderSeq;
    const container = document.getElementById('phone-qr-container');
    const profileDisplay = document.getElementById('profile-qr-display');

    const encryptedUrl = await buildHybridQrV2Url({
        ownerId: 1,
        phone: appState.resident.phone,
        name: appState.resident.name,
        isOffline: appState.resident.isOffline,
        offlineMessage: appState.resident.offlineMessage
    });
    if (seq !== phoneQrRenderSeq) return;

    const isEncrypted = Boolean(encryptedUrl);
    const qrText = encryptedUrl || buildDirectWhatsAppUrl({
        phone: appState.resident.phone,
        name: appState.resident.name,
        condo: appState.resident.condo,
        unitLabel: `Ap ${appState.resident.apt}`
    });
    appState.currentSimulatorQrUrl = qrText;

    if (container) {
        container.innerHTML = '';
        try {
            if (typeof QRCode !== 'undefined') {
                appState.phoneQrInstance = new QRCode(container, {
                    text: qrText,
                    width: 200,
                    height: 200,
                    colorDark: "#000000",
                    colorLight: "#ffffff",
                    correctLevel: isEncrypted ? QRCode.CorrectLevel.L : QRCode.CorrectLevel.M
                });
                fitQrNodesToBox(container);
            } else {
                renderQrUnavailable(container);
            }
        } catch (e) {
            renderQrUnavailable(container);
        }
    }

    if (profileDisplay) {
        profileDisplay.innerHTML = '';
        try {
            if (typeof QRCode !== 'undefined') {
                new QRCode(profileDisplay, {
                    text: qrText,
                    width: 240,
                    height: 240,
                    colorDark: "#000000",
                    colorLight: "#ffffff",
                    correctLevel: isEncrypted ? QRCode.CorrectLevel.L : QRCode.CorrectLevel.M
                });
                fitQrNodesToBox(profileDisplay);
            } else {
                renderQrUnavailable(profileDisplay);
            }
        } catch (e) {
            renderQrUnavailable(profileDisplay);
        }
    }

    const nameEl = document.getElementById('qr-display-name');
    const unitEl = document.getElementById('qr-display-unit');
    if (nameEl) nameEl.textContent = appState.resident.name;
    if (unitEl) unitEl.textContent = `Apto ${appState.resident.apt} • Bloco ${appState.resident.block} • ${appState.resident.condo}`;

    const statusEl = document.getElementById('profile-qr-status');
    if (statusEl) {
        if (appState.resident.isOffline) {
            statusEl.innerHTML = `<span style="width: 5px; height: 5px; background: #ef4444; border-radius: 50%; box-shadow: 0 0 4px #ef4444;"></span> Modo offline ativo (recados)`;
            statusEl.style.color = '#ef4444';
        } else if (isEncrypted) {
            statusEl.innerHTML = `<span style="width: 5px; height: 5px; background: #10b981; border-radius: 50%; box-shadow: 0 0 4px #10b981;"></span> Código v2 ativo e protegido (LGPD)`;
            statusEl.style.color = '#10b981';
        } else {
            statusEl.innerHTML = `<span style="width: 5px; height: 5px; background: #f59e0b; border-radius: 50%; box-shadow: 0 0 4px #f59e0b;"></span> Link direto WhatsApp (WebCrypto indisponível)`;
            statusEl.style.color = '#f59e0b';
        }
    }
}

function switchProfileTab(tab) {
    const viewQr = document.getElementById('profile-view-qr');
    const viewEdit = document.getElementById('profile-view-edit');
    const tabQr = document.getElementById('tab-profile-qr');
    const tabEdit = document.getElementById('tab-profile-edit');

    if (tab === 'qr') {
        if (viewQr) viewQr.style.display = 'flex';
        if (viewEdit) viewEdit.style.display = 'none';
        if (tabQr) {
            tabQr.style.background = 'var(--primary)';
            tabQr.style.color = '#000';
            tabQr.style.fontWeight = '800';
        }
        if (tabEdit) {
            tabEdit.style.background = 'transparent';
            tabEdit.style.color = 'var(--text-muted)';
            tabEdit.style.fontWeight = '600';
        }
        renderPhoneQrCode();
    } else {
        if (viewQr) viewQr.style.display = 'none';
        if (viewEdit) viewEdit.style.display = 'flex';
        if (tabEdit) {
            tabEdit.style.background = 'var(--primary)';
            tabEdit.style.color = '#000';
            tabEdit.style.fontWeight = '800';
        }
        if (tabQr) {
            tabQr.style.background = 'transparent';
            tabQr.style.color = 'var(--text-muted)';
            tabQr.style.fontWeight = '600';
        }
    }
    playAudioBeep(600, 0.06);
}

async function copyQrCodeLink() {
    let qrText = appState.currentSimulatorQrUrl;
    if (!qrText) {
        qrText = (await buildHybridQrV2Url({
            ownerId: 1,
            phone: appState.resident.phone,
            name: appState.resident.name,
            isOffline: appState.resident.isOffline,
            offlineMessage: appState.resident.offlineMessage
        })) || buildDirectWhatsAppUrl({
            phone: appState.resident.phone,
            name: appState.resident.name,
            condo: appState.resident.condo,
            unitLabel: `Ap ${appState.resident.apt}`
        });
        appState.currentSimulatorQrUrl = qrText;
    }

    if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(qrText).then(() => {
            playAudioBeep(800, 0.08);
            showToast("Link copiado para a área de transferência!");
            showDynamicIsland("Link do QR Code copiado", "📋");
        }).catch(() => {
            prompt("Copie o link do seu QR Code:", qrText);
        });
    } else {
        prompt("Copie o link do seu QR Code:", qrText);
    }
}

function openPrintableSheetFromPhone() {
    const sheetSection = document.getElementById('printable-sign-sheet');
    if (sheetSection) {
        sheetSection.scrollIntoView({ behavior: 'smooth', block: 'center' });
        sheetSection.style.boxShadow = '0 0 30px rgba(255, 176, 0, 0.4)';
        setTimeout(() => {
            sheetSection.style.boxShadow = '';
        }, 2000);
        showToast("Folha A4 para portaria pronta para impressão!");
        showDynamicIsland("Folha A4 pronta", "🖨️");
        playAudioBeep(650, 0.1);
    }
}

// Generate QR code for the printable sign generator
async function renderSheetQrCode() {
    const seq = ++sheetQrRenderSeq;
    const container = document.getElementById('sheet-qr-code-box');
    if (!container) return;

    const rawPhone = document.getElementById('gen-phone')?.value || "11999999999";
    const name = document.getElementById('gen-name')?.value || "Morador";
    const condo = document.getElementById('gen-condo')?.value || "Condomínio";
    const unit = document.getElementById('gen-unit')?.value || "Apto";
    const mode = document.getElementById('gen-qr-mode')?.value || "encrypted";
    const footerEl = document.getElementById('sheet-preview-footer');

    let qrText = null;
    let isEncrypted = false;
    if (mode !== 'direct') {
        qrText = await buildHybridQrV2Url({
            ownerId: 1,
            phone: rawPhone,
            name,
            isOffline: false,
            offlineMessage: ''
        });
        isEncrypted = Boolean(qrText);
    }
    if (seq !== sheetQrRenderSeq) return;

    if (!qrText) {
        qrText = buildDirectWhatsAppUrl({
            phone: rawPhone,
            name,
            condo,
            unitLabel: unit
        });
    }
    appState.currentSheetQrUrl = qrText;

    if (footerEl) {
        footerEl.textContent = isEncrypted
            ? "Porteiro Inteligente 2026 • QR Code Criptografado (RSA-OAEP + AES-GCM)"
            : "Porteiro Inteligente 2026 • Link Direto WhatsApp (número visível no QR)";
    }

    container.innerHTML = '';
    try {
        if (typeof QRCode !== 'undefined') {
            appState.sheetQrInstance = new QRCode(container, {
                text: qrText,
                width: 180,
                height: 180,
                colorDark: "#000000",
                colorLight: "#ffffff",
                correctLevel: isEncrypted ? QRCode.CorrectLevel.L : QRCode.CorrectLevel.H
            });
        } else {
            renderQrUnavailable(container);
        }
    } catch (e) {
        renderQrUnavailable(container);
    }
}

// Live update profile from form fields
function updateProfileLive() {
    appState.resident.name = document.getElementById('prof-input-name')?.value || "Morador";
    appState.resident.apt = document.getElementById('prof-input-apt')?.value || "42";
    appState.resident.block = document.getElementById('prof-input-block')?.value || "B";
    appState.resident.phone = document.getElementById('prof-input-phone')?.value || "11999999999";
    appState.resident.condo = document.getElementById('prof-input-condo')?.value || "Residencial";

    const mockName = document.getElementById('mock-resident-name');
    if (mockName) mockName.textContent = `${appState.resident.name} • Apto ${appState.resident.apt}`;

    // Sync with printable sheet inputs
    const genName = document.getElementById('gen-name');
    const genUnit = document.getElementById('gen-unit');
    const genCondo = document.getElementById('gen-condo');
    const genPhone = document.getElementById('gen-phone');
    if (genName) genName.value = appState.resident.name;
    if (genUnit) genUnit.value = `Apto ${appState.resident.apt} - Bloco ${appState.resident.block}`;
    if (genCondo) genCondo.value = appState.resident.condo;
    if (genPhone) genPhone.value = appState.resident.phone;
    updatePrintableSheet();

    renderPhoneQrCode();
}

// Update Printable Sheet Live
function updatePrintableSheet() {
    const condo = document.getElementById('gen-condo').value || "Residencial";
    const unit = document.getElementById('gen-unit').value || "Apartamento";
    const msg = document.getElementById('gen-msg').value || "Aponte a câmera do seu celular para chamar o morador.";

    document.getElementById('sheet-preview-condo').textContent = condo;
    document.getElementById('sheet-preview-unit').textContent = unit;
    document.getElementById('sheet-preview-msg').textContent = msg;

    renderSheetQrCode();
}

// Visitors List Rendering with Interactive Checkout, Delete, and Search
function renderVisitorsList(filter = null) {
    if (filter) appState.currentFilter = filter;
    else filter = appState.currentFilter || 'all';

    const listEl = document.getElementById('phone-visitors-list');
    if (!listEl) return;
    listEl.innerHTML = '';

    let filtered = appState.visitors;
    if (filter === 'active') {
        filtered = filtered.filter(v => v.status === 'active');
    } else if (filter === 'completed') {
        filtered = filtered.filter(v => v.status === 'completed');
    } else if (filter === 'plates') {
        filtered = filtered.filter(v => v.plate && v.plate.trim() !== '');
    }

    if (appState.searchQuery) {
        const q = appState.searchQuery;
        filtered = filtered.filter(v => 
            v.name.toLowerCase().includes(q) || 
            v.apt.toLowerCase().includes(q) || 
            v.role.toLowerCase().includes(q) ||
            (v.plate && v.plate.toLowerCase().includes(q))
        );
    }

    if (filtered.length === 0) {
        listEl.innerHTML = `
            <div style="text-align: center; padding: 28px 10px; color: var(--text-muted); font-size: 10px;">
                <div style="font-size: 26px; margin-bottom: 8px;">🔍</div>
                <div style="font-weight: 700; color: white;">Nenhum visitante encontrado</div>
                <div style="font-size: 9px; margin-top: 4px;">Tente buscar por outro termo ou limpe os filtros</div>
            </div>
        `;
        updateMetrics();
        return;
    }

    filtered.forEach(v => {
        const item = document.createElement('div');
        item.className = 'phone-list-item';
        
        const initials = v.name.split(' ').map(n => n[0]).join('').slice(0, 2).toUpperCase();
        const isActive = v.status === 'active';
        const statusBadge = isActive 
            ? `<span class="badge-status badge-active">No Local</span>` 
            : `<span class="badge-status badge-out">Saída ${escapeHtml(v.checkoutTime || '')}</span>`;

        const plateBadge = v.plate 
            ? `<div class="plate-mercosul-mini" style="margin-left: 4px;" title="Placa do Veículo (Mercosul)">
                 <span class="plate-mercosul-header">BRASIL</span>
                 <span class="plate-mercosul-code">${escapeHtml(v.plate)}</span>
               </div>`
            : '';

        const actionBtn = isActive
            ? `<button class="btn-phone-action" data-action="registerExit" data-arg="${Number(v.id)}" title="Registrar saída">Saída</button>`
            : ``;

        const deleteBtn = `<button class="btn-delete-visit" data-action="deleteVisitMock" data-arg="${Number(v.id)}" title="Excluir registro" style="background: none; border: none; color: #ef4444; font-size: 10px; cursor: pointer; padding: 2px 4px; border-radius: 4px;">🗑️</button>`;

        const timeLabel = v.relative ? `${v.time} • ${v.relative}` : v.time;

        item.innerHTML = `
            <div class="phone-list-avatar">${escapeHtml(initials)}</div>
            <div style="flex: 1; min-width: 0;">
                <div style="font-weight: 700; color: white; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; display: flex; align-items: center; gap: 4px;">
                    <span>${escapeHtml(v.name)}</span>
                    ${plateBadge}
                </div>
                <div style="font-size: 9px; color: var(--text-muted); overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">
                    ${escapeHtml(v.role)} • Ap ${escapeHtml(v.apt)}
                </div>
                <div class="badge-time">${escapeHtml(timeLabel)}</div>
            </div>
            <div style="display: flex; flex-direction: column; align-items: flex-end; gap: 4px;">
                ${statusBadge}
                <div style="display: flex; gap: 3px; align-items: center;">
                    ${actionBtn}
                    ${deleteBtn}
                </div>
            </div>
        `;
        listEl.appendChild(item);
    });

    updateMetrics();
    renderHomeRecentVisits();
}

function filterVisits(type) {
    appState.currentFilter = type;
    const filterTypes = ['all', 'active', 'completed', 'plates'];
    filterTypes.forEach(f => {
        const btn = document.getElementById(`filter-btn-${f}`);
        if (btn) {
            btn.style.background = type === f ? 'var(--primary)' : 'transparent';
            btn.style.color = type === f ? '#000' : 'var(--text-muted)';
            btn.style.fontWeight = type === f ? '800' : '600';
        }
    });

    // Update top stat cards selection state
    const cardAll = document.getElementById('stat-card-all');
    const cardActive = document.getElementById('stat-card-active');
    const cardCompleted = document.getElementById('stat-card-completed');

    if (cardAll) {
        cardAll.style.borderColor = type === 'all' ? 'var(--primary)' : 'rgba(255,255,255,0.08)';
        cardAll.style.background = type === 'all' ? 'rgba(255, 176, 0, 0.08)' : 'rgba(255,255,255,0.03)';
    }
    if (cardActive) {
        cardActive.style.borderColor = type === 'active' ? '#10b981' : 'rgba(255,255,255,0.08)';
        cardActive.style.background = type === 'active' ? 'rgba(16, 185, 129, 0.1)' : 'rgba(255,255,255,0.03)';
    }
    if (cardCompleted) {
        cardCompleted.style.borderColor = type === 'completed' ? '#94a3b8' : 'rgba(255,255,255,0.08)';
        cardCompleted.style.background = type === 'completed' ? 'rgba(148, 163, 184, 0.1)' : 'rgba(255,255,255,0.03)';
    }

    renderVisitorsList(type);
}

// Excluir registro de visita
function deleteVisitMock(id) {
    const index = appState.visitors.findIndex(v => v.id === id);
    if (index !== -1) {
        const removed = appState.visitors.splice(index, 1)[0];
        renderVisitorsList();
        renderHomeRecentVisits();
        playAudioBeep(450, 0.1);
        showToast(`Registro de ${removed.name} excluído!`);
        showDynamicIsland(`Excluído: ${removed.name}`, "🗑️");
    }
}

// Exportar relatório em CSV com UTF-8 BOM
function exportVisitsCsv() {
    if (!appState.visitors || appState.visitors.length === 0) {
        showToast("Nenhuma visita para exportar!");
        return;
    }

    const headers = ["ID", "Nome", "Finalidade", "Apartamento", "Placa", "Horário Entrada", "Status", "Horário Saída"];
    const rows = appState.visitors.map(v => [
        escapeCsvCell(v.id),
        escapeCsvCell(v.name || ''),
        escapeCsvCell(v.role || ''),
        escapeCsvCell(v.apt || ''),
        escapeCsvCell(v.plate || ''),
        escapeCsvCell(v.time || ''),
        escapeCsvCell(v.status === 'active' ? 'No Local' : 'Concluída'),
        escapeCsvCell(v.checkoutTime || '')
    ]);

    const csvContent = "\uFEFF" + [headers.join(";"), ...rows.map(r => r.join(";"))].join("\r\n");
    const blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    const today = new Date().toISOString().split('T')[0];
    link.setAttribute("href", url);
    link.setAttribute("download", `relatorio_visitas_${today}.csv`);
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    URL.revokeObjectURL(url);

    playAudioBeep(750, 0.12);
    showToast("Relatório CSV de visitas exportado!");
    showDynamicIsland("Relatório CSV gerado", "📊");
}

// Register checkout for a visitor
function registerExit(id) {
    const visitor = appState.visitors.find(v => v.id === id);
    if (visitor) {
        const now = new Date();
        const hours = String(now.getHours()).padStart(2, '0');
        const minutes = String(now.getMinutes()).padStart(2, '0');
        visitor.status = 'completed';
        visitor.checkoutTime = `${hours}:${minutes}`;
        visitor.relative = "Agora";
        renderVisitorsList();
        renderHomeRecentVisits();
        playAudioBeep(600, 0.1);
        showToast(`Saída de ${visitor.name} registrada!`);
        showDynamicIsland(`Saída: ${visitor.name}`, "🚪");
    }
}

// Add a new visitor
function openNewVisitModal() {
    document.getElementById('modal-new-visit').style.display = 'flex';
}
function closeNewVisitModal() {
    document.getElementById('modal-new-visit').style.display = 'none';
}

function saveNewVisit() {
    const nameInput = document.getElementById('new-visit-name');
    const aptInput = document.getElementById('new-visit-apt');
    const roleInput = document.getElementById('new-visit-role');
    const plateInput = document.getElementById('new-visit-plate');

    const name = (nameInput.value || '').trim() || 'Entregador iFood';
    const apt = (aptInput.value || '').trim() || '42';
    const role = roleInput.value || 'Entrega';
    const plate = (plateInput ? plateInput.value : '').trim().toUpperCase();

    const now = new Date();
    const time = `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`;

    const newId = appState.visitors.length + 1;
    appState.visitors.unshift({
        id: newId,
        name,
        role,
        apt,
        plate,
        time,
        relative: "Agora",
        status: 'active',
        checkoutTime: null
    });

    closeNewVisitModal();
    nameInput.value = '';
    if (plateInput) plateInput.value = '';
    renderVisitorsList();
    renderHomeRecentVisits();
    playAudioBeep(880, 0.15);
    showToast(`Entrada de ${name} registrada!`);
    showDynamicIsland(`Entrada: ${name} (Ap ${apt})`, "✅");
    changeScreen('home');
}


// Scanner Modal
function openScannerModal() {
    document.getElementById('modal-scanner').style.display = 'flex';
}
function closeScannerModal() {
    document.getElementById('modal-scanner').style.display = 'none';
}

function simulateScanScenario(type) {
    closeScannerModal();
    playAudioBeep(1200, 0.2);

    const modal = document.getElementById('modal-scan-result');
    const body = document.getElementById('scan-result-body');
    if (!modal || !body) return;

    if (type === 'delivery') {
        body.innerHTML = `
            <div style="display: flex; justify-content: space-between; align-items: center;">
                <div style="font-size: 11px; font-weight: 800; color: white;">📦 QR Code Reconhecido!</div>
                <button data-action="closeScanResultModal" style="background: none; border: none; color: var(--text-muted); cursor: pointer; font-size: 14px;">✕</button>
            </div>
            <div style="background: rgba(255,255,255,0.03); border: 1px solid rgba(255,255,255,0.08); border-radius: 10px; padding: 10px;">
                <div style="font-size: 11px; font-weight: 800; color: white;">${escapeHtml(appState.resident.name)}</div>
                <div style="font-size: 9px; color: var(--text-muted);">Apto ${escapeHtml(appState.resident.apt)} • Bloco ${escapeHtml(appState.resident.block)} • ${escapeHtml(appState.resident.condo)}</div>
                <div style="margin-top: 6px; font-size: 9px; color: var(--accent); font-weight: 700;">● Status: Disponível para Atendimento</div>
            </div>
            <div style="display: flex; flex-direction: column; gap: 6px;">
                <button data-action="scanResultWhatsApp" style="padding: 9px; border: none; border-radius: 8px; background: #25D366; color: white; font-size: 10px; font-weight: 800; cursor: pointer; display: flex; align-items: center; justify-content: center; gap: 4px;">
                    💬 Falar no WhatsApp com Morador
                </button>
                <button data-action="scanResultRegisterDelivery" style="padding: 9px; border: 1px solid var(--primary); border-radius: 8px; background: rgba(255,176,0,0.15); color: var(--primary); font-size: 10px; font-weight: 800; cursor: pointer;">
                    📝 Registrar Entrada no Livro de Portaria
                </button>
            </div>
        `;
    } else if (type === 'offline') {
        body.innerHTML = `
            <div style="display: flex; justify-content: space-between; align-items: center;">
                <div style="font-size: 11px; font-weight: 800; color: #FCA5A5;">⛔ Morador Ausente!</div>
                <button data-action="closeScanResultModal" style="background: none; border: none; color: var(--text-muted); cursor: pointer; font-size: 14px;">✕</button>
            </div>
            <div style="background: rgba(239,68,68,0.1); border: 1px solid rgba(239,68,68,0.3); border-radius: 10px; padding: 10px;">
                <div style="font-size: 10px; font-weight: 800; color: #FCA5A5;">Recado do Morador:</div>
                <div style="font-size: 10px; color: white; margin-top: 4px; font-style: italic;">
                    "${escapeHtml(appState.resident.offlineMessage)}"
                </div>
            </div>
            <button data-action="closeScanResultModal" style="padding: 9px; border: none; border-radius: 8px; background: rgba(255,255,255,0.08); color: white; font-size: 10px; font-weight: 700; cursor: pointer;">
                Entendido
            </button>
        `;
    }
    modal.style.display = 'flex';
}

function closeScanResultModal() {
    const modal = document.getElementById('modal-scan-result');
    if (modal) modal.style.display = 'none';
}

function quickRegisterDelivery() {
    const now = new Date();
    const time = `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`;
    appState.visitors.unshift({
        id: appState.visitors.length + 1,
        name: "Entregador Mercado Livre",
        role: "Entrega Encomenda",
        apt: appState.resident.apt,
        time,
        relative: "Agora",
        status: 'active',
        checkoutTime: null
    });
    renderVisitorsList();
    playAudioBeep(880, 0.15);
    showToast("Entrada registrada no Livro!");
    showDynamicIsland(`Encomenda: Ap ${appState.resident.apt}`, "📦");
    changeScreen('history');
}

async function openQrZoomModal() {
    const modal = document.getElementById('modal-qr-zoom');
    const target = document.getElementById('zoom-qr-target');
    if (!modal || !target) return;
    target.innerHTML = '';

    const qrText = appState.currentSimulatorQrUrl ||
        (await buildHybridQrV2Url({
            ownerId: 1,
            phone: appState.resident.phone,
            name: appState.resident.name,
            isOffline: appState.resident.isOffline,
            offlineMessage: appState.resident.offlineMessage
        })) ||
        buildDirectWhatsAppUrl({
            phone: appState.resident.phone,
            name: appState.resident.name,
            condo: appState.resident.condo,
            unitLabel: `Ap ${appState.resident.apt}`
        });
    const isEncrypted = qrText.includes('/scan/v2.');

    try {
        if (typeof QRCode !== 'undefined') {
            new QRCode(target, {
                text: qrText,
                width: 220,
                height: 220,
                colorDark: "#000000",
                colorLight: "#ffffff",
                correctLevel: isEncrypted ? QRCode.CorrectLevel.L : QRCode.CorrectLevel.H
            });
            fitQrNodesToBox(target);
        } else {
            renderQrUnavailable(target);
        }
    } catch (e) {
        renderQrUnavailable(target);
    }
    modal.style.display = 'flex';
}

function closeQrZoomModal() {
    const modal = document.getElementById('modal-qr-zoom');
    if (modal) modal.style.display = 'none';
}

function toggleMobileMenu() {
    const drawer = document.getElementById('mobile-nav-drawer');
    if (drawer) drawer.classList.toggle('open');
}

// Toggle Offline Mock
function toggleOfflineMock() {
    appState.resident.isOffline = !appState.resident.isOffline;
    const toggle = document.getElementById('offline-toggle');
    const knob = document.getElementById('offline-toggle-knob');
    const desc = document.getElementById('offline-desc-sub');

    if (appState.resident.isOffline) {
        toggle.style.background = 'var(--danger)';
        knob.style.left = '19px';
        desc.textContent = "Status: Ausente (Modo Offline Ativo)";
        desc.style.color = "var(--danger)";
        showToast("Modo Ausência ativado!");
        showDynamicIsland("Modo Ausência: Offline Ativo", "⛔");
        playAudioBeep(450, 0.12);
    } else {
        toggle.style.background = 'rgba(255,255,255,0.1)';
        knob.style.left = '3px';
        desc.textContent = "Status: Disponível (Normal)";
        desc.style.color = "var(--accent)";
        showToast("Modo normal restaurado.");
        showDynamicIsland("Portaria: Online Disponível", "🟢");
        playAudioBeep(750, 0.1);
    }
    updateHomePortariaStatus();
    renderPhoneQrCode();
}


function testWhatsAppClick() {
    const cleanPhone = formatBrazilWhatsAppPhone(appState.resident.phone);
    const msg = encodeURIComponent(`Olá ${appState.resident.name}, estou na portaria do ${appState.resident.condo} para entrega no Ap ${appState.resident.apt}.`);
    window.open(`https://wa.me/${cleanPhone}?text=${msg}`, '_blank');
}

function updateMetrics() {
    const activeCount = appState.visitors.filter(v => v.status === 'active').length;
    const completedCount = appState.visitors.filter(v => v.status === 'completed').length;
    const platesCount = appState.visitors.filter(v => v.plate && v.plate.trim() !== '').length;
    const totalToday = appState.visitors.length;

    const elToday = document.getElementById('stat-today');
    const elActive = document.getElementById('stat-active');
    const countAll = document.getElementById('count-all');
    const countActive = document.getElementById('count-active');
    const countCompleted = document.getElementById('count-completed');
    const countPlates = document.getElementById('count-plates');
    const histTotal = document.getElementById('hist-stat-total');
    const histActive = document.getElementById('hist-stat-active');
    const histCompleted = document.getElementById('hist-stat-completed');

    if (elToday) elToday.textContent = totalToday;
    if (elActive) elActive.textContent = activeCount;
    if (countAll) countAll.textContent = totalToday;
    if (countActive) countActive.textContent = activeCount;
    if (countCompleted) countCompleted.textContent = completedCount;
    if (countPlates) countPlates.textContent = platesCount;
    if (histTotal) histTotal.textContent = totalToday;
    if (histActive) histActive.textContent = activeCount;
    if (histCompleted) histCompleted.textContent = completedCount;
}

function exportBackupJson() {
    const dataStr = "data:text/json;charset=utf-8," + encodeURIComponent(JSON.stringify(appState, null, 2));
    const downloadAnchor = document.createElement('a');
    downloadAnchor.setAttribute("href", dataStr);
    downloadAnchor.setAttribute("download", "backup_porteiro_inteligente_2026.json");
    document.body.appendChild(downloadAnchor);
    downloadAnchor.click();
    downloadAnchor.remove();
    showToast("Backup JSON exportado com sucesso!");
}

function resetDemoData() {
    if (confirm("Deseja restaurar os dados de demonstração originais?")) {
        location.reload();
    }
}

function setSimulatorTheme(theme) {
    const screen = document.querySelector('.phone-screen');
    const darkBtn = document.getElementById('theme-btn-dark');
    const lightBtn = document.getElementById('theme-btn-light');
    if (!screen) return;

    if (theme === 'light') {
        screen.classList.add('light-mode');
        if (darkBtn) {
            darkBtn.style.borderColor = 'transparent';
            darkBtn.style.background = 'transparent';
            darkBtn.style.color = 'var(--text-muted)';
        }
        if (lightBtn) {
            lightBtn.style.borderColor = 'var(--primary)';
            lightBtn.style.background = 'rgba(255, 176, 0, 0.15)';
            lightBtn.style.color = 'var(--primary-dark)';
        }
        showToast("Tema Claro ativado no simulador!");
        showDynamicIsland("Tema: Modo Claro", "☀️");
        playAudioBeep(700, 0.08);
    } else {
        screen.classList.remove('light-mode');
        if (darkBtn) {
            darkBtn.style.borderColor = 'var(--primary)';
            darkBtn.style.background = 'rgba(255, 176, 0, 0.15)';
            darkBtn.style.color = 'var(--primary)';
        }
        if (lightBtn) {
            lightBtn.style.borderColor = 'transparent';
            lightBtn.style.background = 'transparent';
            lightBtn.style.color = 'var(--text-muted)';
        }
        showToast("Tema Escuro restaurado!");
        showDynamicIsland("Tema: Modo Escuro", "🌙");
        playAudioBeep(550, 0.08);
    }
}

function setOfflineDuration(hours, btn) {
    document.querySelectorAll('.duration-pill').forEach(p => {
        p.classList.remove('active');
        p.style.borderColor = 'rgba(255,255,255,0.08)';
        p.style.background = 'rgba(255,255,255,0.03)';
        p.style.color = 'var(--text-muted)';
    });
    if (btn) {
        btn.classList.add('active');
        btn.style.borderColor = 'rgba(255, 176, 0, 0.3)';
        btn.style.background = 'rgba(255, 176, 0, 0.12)';
        btn.style.color = 'var(--primary)';
    }
    const label = hours === 1 ? '1 hora' : hours === 4 ? '4 horas' : 'até amanhã';
    showToast(`Duração da ausência definida: ${label}`);
    showDynamicIsland(`Ausência: ${label}`, "⏱️");
    playAudioBeep(600, 0.08);
}

function saveOfflineCustomMsg(val) {
    appState.resident.offlineMessage = val;
    renderPhoneQrCode();
    showToast("Mensagem de ausência atualizada!");
}

function toggleBiometricMock() {
    appState.biometricEnabled = !(appState.biometricEnabled ?? true);
    const toggle = document.getElementById('bio-toggle');
    const knob = document.getElementById('bio-toggle-knob');
    const desc = document.getElementById('bio-desc-sub');
    if (!toggle || !knob) return;

    if (appState.biometricEnabled) {
        toggle.style.background = 'var(--accent)';
        knob.style.left = '19px';
        if (desc) desc.textContent = "Desbloqueio rápido ativado";
        showToast("Biometria / Face ID ativada");
        showDynamicIsland("Biometria: Ativada", "🔒");
        playAudioBeep(650, 0.1);
    } else {
        toggle.style.background = 'rgba(255,255,255,0.1)';
        knob.style.left = '3px';
        if (desc) desc.textContent = "Desbloqueio biométrico desligado";
        showToast("Biometria desativada");
        showDynamicIsland("Biometria: Desativada", "🔓");
        playAudioBeep(400, 0.1);
    }
}

function triggerImportJson() {
    const input = document.getElementById('backup-file-picker');
    if (input) input.click();
}

function importBackupJson(event) {
    const file = event.target.files && event.target.files[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = function(e) {
        try {
            const data = JSON.parse(e.target.result);
            if (data.resident) {
                appState.resident = { ...appState.resident, ...data.resident };
            }
            if (Array.isArray(data.visitors)) {
                appState.visitors = data.visitors;
            }
            renderVisitorsList();
            renderHomeRecentVisits();
            renderPhoneQrCode();
            renderSheetQrCode();
            updateMetrics();
            updateHomePortariaStatus();
            showToast("Backup JSON importado e aplicado!");
            showDynamicIsland("Backup Restaurado", "✅");
            playAudioBeep(800, 0.15);
        } catch (err) {
            showToast("Erro ao processar arquivo JSON.");
            playAudioBeep(300, 0.2);
        }
    };
    reader.readAsText(file);
    event.target.value = '';
}

function clearVisitsHistoryMock() {
    if (confirm("Deseja realmente limpar todo o histórico de visitas? (Os dados do morador serão mantidos)")) {
        appState.visitors = [];
        renderVisitorsList();
        renderHomeRecentVisits();
        updateMetrics();
        showToast("Histórico de visitas limpo com sucesso!");
        showDynamicIsland("Histórico Zerado", "🧹");
        playAudioBeep(500, 0.1);
    }
}

function shareAppMock() {
    const shareData = {
        title: 'Porteiro Inteligente 2026',
        text: 'Conheça o Porteiro Inteligente: app moderno para condomínios com QR Code e privacidade.',
        url: window.location.href
    };
    if (navigator.share) {
        navigator.share(shareData).catch(() => {});
    } else {
        navigator.clipboard.writeText(window.location.href).then(() => {
            showToast("Link copiado para a área de transferência!");
            showDynamicIsland("Link do App Copiado", "📋");
        }).catch(() => {
            showToast("Compartilhe: " + window.location.href);
        });
    }
}

function downloadQrCodePng() {
    const img = document.querySelector('#profile-qr-display img') || 
                document.querySelector('#profile-qr-display canvas') ||
                document.querySelector('#zoom-qr-target img') ||
                document.querySelector('#zoom-qr-target canvas') ||
                document.querySelector('#phone-qr-container img') || 
                document.querySelector('#phone-qr-container canvas');
    if (!img) return;
    const link = document.createElement('a');
    link.download = `qrcode_apto_${appState.resident.apt}.png`;
    link.href = img.src || img.toDataURL("image/png");
    link.click();
    playAudioBeep(700, 0.1);
    showToast("QR Code PNG baixado com sucesso!");
    showDynamicIsland(`QR Code Ap ${appState.resident.apt} salvo`, "💾");
}

function downloadSignQrPng() {
    const img = document.querySelector('#sheet-qr-code-box img') || document.querySelector('#sheet-qr-code-box canvas');
    if (!img) return;
    const link = document.createElement('a');
    link.download = `placa_qrcode_portaria.png`;
    link.href = img.src || img.toDataURL("image/png");
    link.click();
    showToast("Imagem da placa baixada com sucesso!");
}

// Synthesize Beep Sound using Web Audio API (Zero external MP3 files needed)
function playAudioBeep(freq = 800, duration = 0.15) {
    try {
        const ctx = new (window.AudioContext || window.webkitAudioContext)();
        const osc = ctx.createOscillator();
        const gain = ctx.createGain();
        osc.type = 'sine';
        osc.frequency.setValueAtTime(freq, ctx.currentTime);
        gain.gain.setValueAtTime(0.1, ctx.currentTime);
        gain.gain.exponentialRampToValueAtTime(0.01, ctx.currentTime + duration);
        osc.connect(gain);
        gain.connect(ctx.destination);
        osc.start();
        osc.stop(ctx.currentTime + duration);
    } catch (e) {
        // AudioContext not allowed or disabled
    }
}

// Toast Helper
function showToast(message) {
    const toast = document.getElementById('toast');
    const text = document.getElementById('toast-text');
    if (!toast || !text) return;
    text.textContent = message;
    toast.classList.add('show');
    setTimeout(() => {
        toast.classList.remove('show');
    }, 3000);
}

// FAQ Toggle
function toggleFaq(element) {
    const item = element.parentElement;
    item.classList.toggle('active');
}

// PWA Service Worker Registration
if ('serviceWorker' in navigator) {
    window.addEventListener('load', () => {
        navigator.serviceWorker.register('./sw.js').then((reg) => {
            reg.update();
        }).catch(() => {});
    });
}

// Delegação de eventos para eliminar handlers inline (compatível com CSP script-src 'self')
document.addEventListener('click', (event) => {
    const target = event.target.closest('[data-action]');
    if (!target) return;

    const action = target.dataset.action;
    const arg = target.dataset.arg;
    const arg2 = target.dataset.arg2;

    switch (action) {
        case 'toggleMobileMenu': toggleMobileMenu(); break;
        case 'showDynamicIsland': showDynamicIsland(arg || '', arg2 || '🛡️'); break;
        case 'togglePhoneTheme': togglePhoneTheme(); break;
        case 'openScannerModal': openScannerModal(); break;
        case 'openQrZoomModal': openQrZoomModal(); break;
        case 'testWhatsAppClick': testWhatsAppClick(); break;
        case 'goToHistoryWithFilter': goToHistoryWithFilter(arg); break;
        case 'changeScreen': changeScreen(arg); break;
        case 'openNewVisitModal': openNewVisitModal(); break;
        case 'quickFilterPlates': quickFilterPlates(); break;
        case 'toggleOfflineFromHome': toggleOfflineFromHome(); break;
        case 'exportVisitsCsv': exportVisitsCsv(); break;
        case 'filterVisits': filterVisits(arg); break;
        case 'clearSearchVisits': clearSearchVisits(); break;
        case 'openPrintableSheetFromPhone': openPrintableSheetFromPhone(); break;
        case 'switchProfileTab': switchProfileTab(arg); break;
        case 'downloadQrCodePng': downloadQrCodePng(); break;
        case 'copyQrCodeLink': copyQrCodeLink(); break;
        case 'setSimulatorTheme': setSimulatorTheme(arg); break;
        case 'toggleOfflineMock': toggleOfflineMock(); break;
        case 'setOfflineDuration': setOfflineDuration(Number(arg), target); break;
        case 'toggleBiometricMock': toggleBiometricMock(); break;
        case 'exportBackupJson': exportBackupJson(); break;
        case 'triggerImportJson': triggerImportJson(); break;
        case 'clearVisitsHistoryMock': clearVisitsHistoryMock(); break;
        case 'resetDemoData': resetDemoData(); break;
        case 'shareAppMock': shareAppMock(); break;
        case 'closeNewVisitModal': closeNewVisitModal(); break;
        case 'saveNewVisit': saveNewVisit(); break;
        case 'closeScannerModal': closeScannerModal(); break;
        case 'simulateScanScenario': simulateScanScenario(arg); break;
        case 'closeQrZoomModal': closeQrZoomModal(); break;
        case 'printPage': window.print(); break;
        case 'downloadSignQrPng': downloadSignQrPng(); break;
        case 'toggleFaq': toggleFaq(target); break;
        case 'registerExit': registerExit(Number(arg)); break;
        case 'deleteVisitMock': deleteVisitMock(Number(arg)); break;
        case 'closeScanResultModal': closeScanResultModal(); break;
        case 'scanResultWhatsApp':
            testWhatsAppClick();
            closeScanResultModal();
            break;
        case 'scanResultRegisterDelivery':
            quickRegisterDelivery();
            closeScanResultModal();
            break;
        default:
            break;
    }
});

document.addEventListener('input', (event) => {
    const target = event.target.closest('[data-input]');
    if (!target) return;

    switch (target.dataset.input) {
        case 'onSearchVisitsLive': onSearchVisitsLive(target.value); break;
        case 'updateProfileLive': updateProfileLive(); break;
        case 'updatePrintableSheet': updatePrintableSheet(); break;
        default: break;
    }
});

document.addEventListener('change', (event) => {
    const target = event.target.closest('[data-change]');
    if (!target) return;

    switch (target.dataset.change) {
        case 'saveOfflineCustomMsg': saveOfflineCustomMsg(target.value); break;
        case 'importBackupJson': importBackupJson(event); break;
        case 'updatePrintableSheet': updatePrintableSheet(); break;
        default: break;
    }
});
