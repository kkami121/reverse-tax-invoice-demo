'use strict';

const $ = id => document.getElementById(id);
const val = id => $(id).value.trim();
const picked = name => document.querySelector(`input[name="${name}"]:checked`).value;
const digits = v => String(v ?? '').replace(/\D/g, '');
const won = n => Number(n || 0).toLocaleString('ko-KR');
const esc = v => String(v ?? '').replace(/[&<>"']/g, c => '&#' + c.charCodeAt(0) + ';');
const isoDay = d => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;

/** 20261227 → 2026.12.27, 20261227093000 → 2026.12.27 09:30. 형식이 다르면 받은 그대로 보여준다. */
function fmtDate(v) {
    const m = /^(\d{4})(\d{2})(\d{2})(?:(\d{2})(\d{2})\d{0,2})?$/.exec(v ?? '');
    return m ? `${m[1]}.${m[2]}.${m[3]}${m[4] ? ` ${m[4]}:${m[5]}` : ''}` : (v ?? '');
}
function fmtBizNo(v) {
    return [digits(v).slice(0, 3), digits(v).slice(3, 5), digits(v).slice(5, 10)].filter(Boolean).join('-');
}
/** 숫자 10자리이고 마지막 자리가 검증식과 맞는지 본다. 서버의 IssueRequestValidator와 같은 규칙이다. */
function isBizNo(v) {
    const d = [...digits(v)].map(Number);
    if (d.length !== 10) return false;
    const sum = [1, 3, 7, 1, 3, 7, 1, 3, 5].reduce((n, w, i) => n + w * d[i], Math.floor(d[8] * 5 / 10));
    return (10 - sum % 10) % 10 === d[9];
}
/** 전화번호를 세 부분으로 나눈다. 가운데 자리는 남는 자릿수만큼 쓴다. */
function phoneParts(v) {
    const d = digits(v).slice(0, 11);
    const head = d.startsWith('02') ? 2 : 3;
    const rest = d.slice(head);
    const mid = rest.length > 7 ? 4 : 3;
    return [d.slice(0, head), rest.slice(0, mid), rest.slice(mid, mid + 4)];
}

async function post(path, body) {
    const res = await fetch(path, {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body)
    });
    if (!res.ok) throw new Error('HTTP ' + res.status);
    return res.json();
}

// ── 화면 전환
const TABS = ['issue', 'state', 'list'];

function showTab(name) {
    TABS.forEach(t => { $('tab-' + t).hidden = t !== name; });
    document.querySelectorAll('.nav button').forEach(b => {
        if (b.dataset.tab === name) b.setAttribute('aria-current', 'page'); else b.removeAttribute('aria-current');
    });
    if (location.hash !== '#' + name) history.replaceState(null, '', '#' + name);
    window.scrollTo(0, 0);
    if (name === 'state') searchState();
    if (name === 'list') searchList();
}

// ── 거래 당사자 입력칸
const PARTY_FIELDS = [
    // key, 이름, 칸 너비, 필수(s: 공급자, b: 공급받는자), 추가 속성
    ['BusinessNo', '사업자등록번호', 'c4', 'sb', 'inputmode="numeric" maxlength="12" placeholder="000-00-00000"'],
    ['Name', '상호', 'c5', 'sb', ''],
    ['Ceo', '대표자', 'c3', 'sb', ''],
    ['BusinessType', '업태', 'c6 half', '', ''],
    ['BusinessItem', '업종', 'c6 half', '', ''],
    ['Postcode', '우편번호', 'c2', 'b', 'inputmode="numeric" maxlength="5"'],
    ['Address', '주소', 'c6', 'sb', ''],
    ['AddressDetail', '상세주소', 'c4', 's', ''],
    ['Contact', '담당자', 'c3', 'sb', ''],
    ['Phone', '연락처', 'c4', 's', 'inputmode="tel" maxlength="13" placeholder="010-0000-0000"'],
    ['Email', '이메일', 'c5', 'sb', 'inputmode="email"'],
];
const BUYER_DEFAULTS = {
    BusinessNo: '000-00-00000', Name: '샘플상사', Ceo: '홍길동', Phone: '010-0000-0000',
    Postcode: '00000', Address: '샘플시 예시구 데모로 1'
};

document.querySelectorAll('[data-party]').forEach(box => {
    const side = box.dataset.party;
    box.innerHTML = PARTY_FIELDS.map(([key, label, width, need, attrs]) => `
        <label class="field ${width}"><span>${label}${need.includes(side[0]) ? ' <i aria-hidden="true">*</i>' : ''}</span>
            <input id="${side}${key}" ${need.includes(side[0]) ? 'aria-required="true"' : ''} ${attrs}></label>`).join('');
    const no = $(side + 'BusinessNo');
    no.addEventListener('input', () => { no.value = fmtBizNo(no.value); });
    const phone = $(side + 'Phone');
    phone.addEventListener('change', () => { phone.value = phoneParts(phone.value).filter(Boolean).join('-'); });
    const post = $(side + 'Postcode');
    post.addEventListener('input', () => { post.value = digits(post.value); });
});
Object.entries(BUYER_DEFAULTS).forEach(([key, value]) => { $('buyer' + key).value = value; });

function renderBuyerBrief() {
    $('buyerBrief').innerHTML = `
        <strong>${esc(val('buyerName')) || '상호 없음'}</strong><span>${esc(val('buyerBusinessNo'))} 대표 ${esc(val('buyerCeo'))}</span>
        <strong>${esc(val('buyerContact')) || '담당자 없음'}</strong><span>${esc(val('buyerEmail'))}</span>`;
}
function openBuyer(open) {
    $('buyerFields').hidden = !open;
    $('buyerBrief').hidden = open;
    $('buyerToggle').textContent = open ? '접기' : '정보 수정';
    $('buyerToggle').setAttribute('aria-expanded', open);
    renderBuyerBrief();
}
$('buyerToggle').addEventListener('click', () => openBuyer($('buyerFields').hidden));

// ── 품목
const moneyInput = el => { const d = digits(el.value); el.value = d ? won(d) : ''; };
const lineRows = () => [...$('lineRows').children];
const cell = (tr, key) => tr.querySelector(`[data-k="${key}"]`);

function addLine() {
    const tr = document.createElement('tr');
    const n = () => lineRows().indexOf(tr) + 1;
    tr.innerHTML = `
        <td><input data-k="date" type="date" aria-label="거래일" value="${isoDay(new Date())}"></td>
        <td><input data-k="product" aria-label="품목명"></td>
        <td><input data-k="spec" aria-label="규격"></td>
        <td><input data-k="quantity" class="num" inputmode="numeric" aria-label="수량"></td>
        <td><input data-k="unitPrice" class="num" inputmode="numeric" aria-label="단가"></td>
        <td><input data-k="supply" class="num" readonly tabindex="-1" aria-label="공급가액"></td>
        <td><input data-k="tax" class="num" inputmode="numeric" aria-label="세액"></td>
        <td><input data-k="note" aria-label="품목 비고"></td>
        <td><button type="button" class="icon-btn" aria-label="품목 삭제"><svg><use href="#i-x"/></svg></button></td>`;
    ['quantity', 'unitPrice'].forEach(k => cell(tr, k).addEventListener('input', e => {
        moneyInput(e.target);
        delete tr.dataset.taxEdited;
        recalc();
    }));
    // 세액은 자동으로 채우되, 직접 고친 값은 수량이나 단가를 바꾸기 전까지 유지한다.
    cell(tr, 'tax').addEventListener('input', e => { moneyInput(e.target); tr.dataset.taxEdited = '1'; recalc(); });
    tr.querySelector('.icon-btn').addEventListener('click', () => {
        const at = n();
        tr.remove();
        recalc();
        (lineRows()[Math.min(at, lineRows().length) - 1]?.querySelector('.icon-btn') ?? $('addLine')).focus();
    });
    $('lineRows').append(tr);
    recalc();
    return tr;
}

function recalc() {
    const taxable = picked('taxation') === 'TAXABLE';
    let supplyTotal = 0, taxTotal = 0;
    lineRows().forEach(tr => {
        const supply = Number(digits(cell(tr, 'quantity').value)) * Number(digits(cell(tr, 'unitPrice').value));
        const tax = cell(tr, 'tax');
        cell(tr, 'supply').value = supply ? won(supply) : '';
        tax.readOnly = !taxable;
        if (!taxable) tax.value = supply ? '0' : '';
        else if (!tr.dataset.taxEdited) tax.value = supply ? won(Math.floor(supply / 10)) : '';
        supplyTotal += supply;
        taxTotal += Number(digits(tax.value));
    });
    $('supplyTotal').textContent = won(supplyTotal);
    $('taxTotal').textContent = won(taxTotal);
    $('grandTotal').textContent = won(supplyTotal + taxTotal);
}

$('addLine').addEventListener('click', () => cell(addLine(), 'product').focus());
document.querySelectorAll('input[name="taxation"]').forEach(r => r.addEventListener('change', () => {
    lineRows().forEach(tr => delete tr.dataset.taxEdited);
    recalc();
}));
document.querySelectorAll('[data-money]').forEach(el => el.addEventListener('input', () => moneyInput(el)));

const isAmended = () => val('documentKind').startsWith('AMENDED');
$('documentKind').addEventListener('change', () => {
    document.querySelectorAll('[data-amend]').forEach(el => { el.hidden = !isAmended(); });
});

// ── 검증: 칸 아래에 이유를 적고 첫 번째 칸으로 이동한다.
function setError(input, message) {
    input.setAttribute('aria-invalid', 'true');
    const field = input.closest('.field');
    if (!field) return;
    const p = document.createElement('span');
    p.className = 'err';
    p.textContent = message;
    field.append(p);
}
function clearErrors() {
    document.querySelectorAll('#issueForm [aria-invalid]').forEach(el => el.removeAttribute('aria-invalid'));
    document.querySelectorAll('#issueForm .field .err').forEach(el => el.remove());
    $('linesError').textContent = '';
    $('formError').textContent = '';
}
$('issueForm').addEventListener('input', e => {
    if (e.target.getAttribute('aria-invalid')) {
        e.target.removeAttribute('aria-invalid');
        e.target.closest('.field')?.querySelector('.err')?.remove();
    }
});

function validate() {
    clearErrors();
    const bad = [];
    const fail = (input, message) => { setError(input, message); bad.push(input); };

    ['supplier', 'buyer'].forEach(side => PARTY_FIELDS.forEach(([key, label, , need]) => {
        const input = $(side + key);
        const value = input.value.trim();
        const required = need.includes(side[0]) || (key === 'Phone' && side === 'buyer' && val('smsRequested') === 'Y');
        if (!value) {
            if (required) fail(input, '입력해 주세요.');
        } else if (key === 'BusinessNo' && digits(value).length !== 10) {
            fail(input, '숫자 10자리로 입력해 주세요.');
        } else if (key === 'BusinessNo' && !isBizNo(value)) {
            fail(input, '없는 번호입니다. 다시 확인해 주세요.');
        } else if (key === 'Postcode' && value.length !== 5) {
            fail(input, '숫자 5자리로 입력해 주세요.');
        } else if (key === 'Email' && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value)) {
            fail(input, '이메일 주소를 확인해 주세요.');
        } else if (key === 'Phone' && digits(value).length < 9) {
            fail(input, '번호를 끝까지 입력해 주세요.');
        }
    }));
    if (bad.some(el => el.id.startsWith('buyer'))) openBuyer(true);

    const taxable = picked('taxation') === 'TAXABLE';
    const lineMessages = [];
    const wrongTax = [];
    lineRows().forEach((tr, i) => {
        const missing = [];
        const need = (key, label) => { setError(cell(tr, key), ''); bad.push(cell(tr, key)); missing.push(label); };
        if (!cell(tr, 'date').value) need('date', '거래일');
        if (!Number(digits(cell(tr, 'quantity').value))) need('quantity', '수량');
        if (!Number(digits(cell(tr, 'unitPrice').value))) need('unitPrice', '단가');
        const supply = Number(digits(cell(tr, 'supply').value));
        if (taxable && supply && !cell(tr, 'tax').value) need('tax', '세액');
        else if (taxable && Math.abs(Number(digits(cell(tr, 'tax').value)) * 10 - supply) >= 100) {
            setError(cell(tr, 'tax'), '');
            bad.push(cell(tr, 'tax'));
            wrongTax.push(i + 1);
        }
        if (missing.length) lineMessages.push(`${i + 1}번 품목의 ${missing.join(', ')}을(를) 입력해 주세요.`);
    });
    if (wrongTax.length) lineMessages.push(`${wrongTax.join(', ')}번 품목의 세액이 공급가액의 10%와 다릅니다.`);
    if (!lineRows().length) {
        lineMessages.push('품목을 1건 이상 추가해 주세요.');
        bad.push($('addLine'));
    }
    $('linesError').textContent = lineMessages.join(' ');

    if (bad.length) {
        $('formError').textContent = `확인이 필요한 칸이 ${bad.length}개 있습니다.`;
        bad[0].focus();
        bad[0].scrollIntoView({ block: 'center' });
    }
    return !bad.length;
}

// ── 역발행 요청
function partyBody(side) {
    const [phone1, phone2, phone3] = phoneParts(val(side + 'Phone'));
    return {
        businessNo: digits(val(side + 'BusinessNo')), name: val(side + 'Name'), ceo: val(side + 'Ceo'),
        businessType: val(side + 'BusinessType'), businessItem: val(side + 'BusinessItem'),
        postcode: val(side + 'Postcode'), address: val(side + 'Address'), addressDetail: val(side + 'AddressDetail'),
        contact: val(side + 'Contact'), phone1, phone2, phone3, email: val(side + 'Email'),
    };
}

function requestBody() {
    return {
        requesterId: val('requesterId'),
        documentKind: val('documentKind'),
        amendReason: isAmended() ? val('amendReason') : '',
        originalApprovalId: isAmended() ? val('originalApprovalId') : '',
        deliveryTarget: val('deliveryTarget'),
        taxation: picked('taxation'),
        settlement: picked('settlement'),
        writtenOn: digits(val('writtenOn')),
        paidCash: digits(val('paidCash')), paidCheck: digits(val('paidCheck')),
        paidNote: digits(val('paidNote')), paidCredit: digits(val('paidCredit')),
        supplyTotal: digits($('supplyTotal').textContent),
        taxTotal: digits($('taxTotal').textContent),
        grandTotal: digits($('grandTotal').textContent),
        supplier: partyBody('supplier'),
        buyer: partyBody('buyer'),
        note: val('note'),
        smsRequested: val('smsRequested'),
        lines: lineRows().map((tr, i) => {
            const [year, month, day] = cell(tr, 'date').value.split('-');
            const text = key => cell(tr, key).value.trim();
            return {
                lineNo: String(i + 1), year, month, day,
                product: text('product'), spec: text('spec'),
                quantity: digits(text('quantity')), unitPrice: digits(text('unitPrice')),
                supply: digits(text('supply')), tax: digits(text('tax')), note: text('note'),
            };
        }),
    };
}

/** 보내기 전에 실제 세금계산서와 같은 배치로 보여준다. */
function renderPaper(b) {
    const partyRows = [
        ['등록번호', p => `<b class="big">${esc(fmtBizNo(p.businessNo))}</b>`],
        ['상호', p => esc(p.name), '성명', p => esc(p.ceo)],
        ['주소', p => esc([p.address, p.addressDetail].filter(Boolean).join(' '))],
        ['업태', p => esc(p.businessType), '종목', p => esc(p.businessItem)],
        ['담당자', p => esc(p.contact), '연락처', p => esc([p.phone1, p.phone2, p.phone3].filter(Boolean).join('-'))],
        ['이메일', p => esc(p.email)],
    ];
    const half = (row, p, cls) => row.length === 2
        ? `<th class="${cls}">${row[0]}</th><td colspan="3">${row[1](p)}</td>`
        : `<th class="${cls}">${row[0]}</th><td>${row[1](p)}</td><th class="${cls}">${row[2]}</th><td>${row[3](p)}</td>`;
    const partyCols = '<col style="width:28px"><col style="width:60px"><col><col style="width:54px"><col style="width:120px">';
    const selected = id => $(id).selectedOptions[0].textContent;
    const settlement = b.settlement === 'CLAIM' ? '청구' : '영수';

    $('paper').innerHTML = `
        <div class="paper-title"><strong>전자${esc(selected('documentKind').replace(/^(수정|매입)\s?/, ''))}</strong><span>공급받는자 작성 (역발행)</span></div>
        <table><colgroup>${partyCols}${partyCols}</colgroup>${partyRows.map((row, i) => `<tr>
            ${i ? '' : `<th class="side-label s" rowspan="6">공급자</th>`}${half(row, b.supplier, 's-th')}
            ${i ? '' : `<th class="side-label" rowspan="6">공급받는자</th>`}${half(row, b.buyer, '')}</tr>`).join('')}</table>
        <table><tr><th>작성일자</th><th>공급가액</th><th>세액</th><th>합계금액</th></tr>
            <tr><td class="mid">${esc(fmtDate(b.writtenOn))}</td><td class="num">${won(b.supplyTotal)}</td><td class="num">${won(b.taxTotal)}</td><td class="num big">${won(b.grandTotal)}</td></tr></table>
        ${isAmended() ? `<table><colgroup><col style="width:88px"><col><col style="width:88px"><col></colgroup><tr><th>수정 사유</th><td>${b.amendReason ? esc(selected('amendReason')) : ''}</td><th>원본 승인</th><td>${esc(b.originalApprovalId)}</td></tr></table>` : ''}
        <table><colgroup><col style="width:88px"><col></colgroup><tr><th>비고</th><td>${esc(b.note)}</td></tr></table>
        <table><colgroup><col style="width:56px"><col><col style="width:72px"><col style="width:60px"><col style="width:88px"><col style="width:104px"><col style="width:92px"><col style="width:90px"></colgroup>
            <tr><th>월일</th><th>품목</th><th>규격</th><th>수량</th><th>단가</th><th>공급가액</th><th>세액</th><th>비고</th></tr>
            ${b.lines.map(l => `<tr><td class="mid">${esc(l.month)}.${esc(l.day)}</td><td>${esc(l.product)}</td><td class="mid">${esc(l.spec)}</td>
                <td class="num">${won(l.quantity)}</td><td class="num">${won(l.unitPrice)}</td><td class="num">${won(l.supply)}</td><td class="num">${won(l.tax)}</td><td>${esc(l.note)}</td></tr>`).join('')}</table>
        <table><tr><th>현금</th><th>수표</th><th>어음</th><th>외상미수금</th><td rowspan="2" class="mid">이 금액을 <b>${settlement}</b>함</td></tr>
            <tr>${['paidCash', 'paidCheck', 'paidNote', 'paidCredit'].map(k => `<td class="num">${b[k] ? won(b[k]) : ''}</td>`).join('')}</tr></table>`;
}

let pending = null;        // 확인 중인 요청
let unanswered = null;     // 응답을 받지 못한 마지막 요청. 같은 내용을 다시 보내면 경고한다.
let sending = false;

$('issueForm').addEventListener('submit', e => {
    e.preventDefault();
    if (!validate()) return;
    pending = requestBody();
    renderPaper(pending);
    $('confirmLead').textContent = `${pending.supplier.name}에 승인을 요청합니다. 보낸 뒤에는 이 화면에서 고칠 수 없습니다.`;
    $('resendWarning').hidden = unanswered !== JSON.stringify(pending);
    $('confirmDialog').showModal();
    $('confirmDialog').scrollTop = 0;
});
$('confirmBack').addEventListener('click', () => $('confirmDialog').close());
$('confirmDialog').addEventListener('cancel', e => { if (sending) e.preventDefault(); });

$('confirmSend').addEventListener('click', sendPending);

async function sendPending() {
    if (sending) return;
    sending = true;
    const send = $('confirmSend');
    send.disabled = $('confirmBack').disabled = true;
    send.textContent = '보내는 중';
    let result;
    try {
        result = await post('invoices/issue', pending);
    } catch {
        // 요청이 서버에 닿았는지 알 수 없으므로 실패로 단정하지 않는다.
        result = { success: false, unknown: true, code: 'API_NO_RESPONSE', message: '서버의 응답을 받지 못했습니다.' };
    }
    sending = false;
    send.disabled = $('confirmBack').disabled = false;
    send.textContent = '역발행 요청 보내기';
    $('confirmDialog').close();

    const { unknown } = result;
    delete pending.resendOf;
    unanswered = unknown ? JSON.stringify(pending) : null;
    if (result.success) {
        showResult('', '역발행 요청을 보냈습니다', `${pending.supplier.name}의 승인을 기다립니다.`,
            result.approvalNumber ? '승인번호 ' + result.approvalNumber : '');
        resetForm();
    } else if (unknown) {
        showResult('is-unknown', '처리됐는지 확인이 필요합니다',
            `${result.message || ''} 다시 보내면 중복 발행될 수 있으니 역발행 상태를 먼저 확인하세요.`, '');
    } else if (result.code === 'DUPLICATE_REQUEST') {
        showResult('is-unknown', '같은 거래를 이미 보냈습니다', result.duplicateOf
            ? `${result.message} 공급자가 반려했거나 처리되지 않은 것을 확인했을 때만 다시 보내세요.` : result.message, '', result.duplicateOf);
    } else {
        showResult('is-fail', '역발행 요청이 거절됐습니다', result.message || '입력한 내용을 확인해 주세요.',
            result.code ? '오류코드 ' + result.code : '');
    }
}

function showResult(cls, title, message, sub, duplicateOf) {
    $('resultResend').hidden = !duplicateOf;
    $('resultResend').onclick = () => {
        $('resultDialog').close();
        pending.resendOf = duplicateOf;
        sendPending();
    };
    $('resultDialog').className = 'dlg ' + cls;
    $('resultTitle').textContent = title;
    $('resultMsg').textContent = message;
    $('resultSub').textContent = sub;
    $('resultState').hidden = cls === 'is-fail';
    $('resultDialog').showModal();
}
$('resultClose').addEventListener('click', () => $('resultDialog').close());
$('resultState').addEventListener('click', () => { $('resultDialog').close(); showTab('state'); });

/** 보낸 내용이 남아 있으면 한 번 더 보낼 수 있으므로, 성공하면 거래 내용을 비운다. */
function resetForm() {
    PARTY_FIELDS.forEach(([key]) => { $('supplier' + key).value = ''; });
    ['note', 'paidCash', 'paidCheck', 'paidNote', 'paidCredit', 'originalApprovalId', 'amendReason'].forEach(id => { $(id).value = ''; });
    $('lineRows').replaceChildren();
    addLine();
    clearErrors();
    openBuyer(false);
}

// ── 조회 결과 공통
const PAGE_SIZE = 10;

function showNotice(box, title, message, retry) {
    box.innerHTML = `<div class="empty"><strong>${esc(title)}</strong>${esc(message)}${retry ? '<br><button type="button" class="btn">다시 조회</button>' : ''}</div>`;
    if (retry) box.querySelector('button').addEventListener('click', retry);
}

function renderTable(box, rows, page, head, row) {
    const pages = Math.max(1, Math.ceil(rows.length / PAGE_SIZE));
    page = Math.min(page, pages);
    const from = Math.min(Math.max(1, page - 2), Math.max(1, pages - 4));
    const numbers = Array.from({ length: Math.min(5, pages) }, (_, i) => from + i);
    box.innerHTML = rows.length ? `
        <div class="tbl-wrap"><table class="tbl"><thead><tr>${head}</tr></thead>
            <tbody>${rows.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE).map(row).join('')}</tbody></table></div>
        ${pages > 1 ? `<nav class="pager" aria-label="페이지">
            <button type="button" data-page="${page - 1}" aria-label="이전 페이지" ${page === 1 ? 'disabled' : ''}><svg><use href="#i-prev"/></svg></button>
            ${numbers.map(p => `<button type="button" data-page="${p}" ${p === page ? 'aria-current="page"' : ''}>${p}</button>`).join('')}
            <button type="button" data-page="${page + 1}" aria-label="다음 페이지" ${page === pages ? 'disabled' : ''}><svg><use href="#i-next"/></svg></button></nav>` : ''}`
        : '<div class="empty"><strong>조건에 맞는 내역이 없습니다</strong>검색어나 상태를 바꿔 보세요.</div>';
    box.querySelectorAll('[data-page]').forEach(b =>
        b.addEventListener('click', () => renderTable(box, rows, Number(b.dataset.page), head, row)));
}

/** 늦게 도착한 이전 조회가 최신 결과를 덮지 않게 한다. */
const latest = {};
async function search(name, path, body, onRows, retry) {
    const box = $(name + 'Result');
    const ticket = latest[name] = (latest[name] ?? 0) + 1;
    showNotice(box, '조회하고 있습니다', '');
    let data;
    try {
        data = await post(path, body);
    } catch {
        data = { success: false, message: '서버에 연결하지 못했습니다. 잠시 후 다시 조회해 주세요.' };
    }
    if (ticket !== latest[name]) return;
    if (!data.success) {
        showNotice(box, '조회하지 못했습니다', [data.message, data.code && `(${data.code})`].filter(Boolean).join(' '), retry);
    } else if (!data.rows?.length) {
        showNotice(box, '조건에 맞는 내역이 없습니다', '조회 조건을 바꿔 다시 조회해 보세요.');
    } else {
        onRows(box, data.rows);
    }
}

// ── 역발행 상태
const STATE_CLASS = { REQUESTED: 'requested', APPROVED: 'approved', REJECTED: 'rejected', SENT: 'sent' };

function searchState() {
    const from = val('s-from'), to = val('s-to');
    const days = (new Date(to) - new Date(from)) / 86400000;
    const error = !from || !to ? '시작일과 종료일을 입력해 주세요.'
        : days < 0 ? '종료일이 시작일보다 빠릅니다.'
        : days > 31 ? '한 번에 최대 31일까지 조회할 수 있습니다.' : '';
    $('stateError').textContent = error;
    if (error) return;
    search('state', 'invoices/state', {
        dateBasis: val('s-dateBasis'), from: digits(from), to: digits(to), requesterId: val('s-requesterId'),
    }, renderState, searchState);
}

function renderState(box, rows) {
    // 상태 이름은 API마다 다를 수 있어 받은 결과에서 모은다.
    const counts = new Map();
    rows.forEach(r => counts.set(r.stateName, (counts.get(r.stateName) ?? 0) + 1));
    box.innerHTML = `<div class="bar"><div class="chips" role="group" aria-label="상태별로 보기">
        <button type="button" aria-pressed="true">전체<b>${rows.length}</b></button>
        ${[...counts].map(([name, n]) => `<button type="button" data-name="${esc(name)}" aria-pressed="false">${esc(name)}<b>${n}</b></button>`).join('')}
        </div></div><div class="table-slot"></div>`;
    const slot = box.querySelector('.table-slot');
    const draw = list => renderTable(slot, list, 1,
        '<th>상태</th><th>발행 ID</th><th>발행일</th><th>상태 변경</th><th>결과</th><th>결과코드</th><th>ERP 사용자 ID</th>',
        r => `<tr><td><span class="state ${STATE_CLASS[r.stateCode] ?? ''}">${esc(r.stateName)}</span>${r.deleted === 'Y' ? ' <span class="state">삭제됨</span>' : ''}</td>
            <td>${esc(r.issuanceId)}</td><td>${esc(fmtDate(r.issuedOn))}</td><td>${esc(fmtDate(r.stateAt))}</td>
            <td>${esc(r.outcomeMessage) || '<span class="sub">진행 중</span>'}</td><td class="sub">${esc(r.outcomeCode)}</td><td class="sub">${esc(r.requesterId)}</td></tr>`);
    box.querySelectorAll('.chips button').forEach(b => b.addEventListener('click', () => {
        box.querySelectorAll('.chips button').forEach(o => o.setAttribute('aria-pressed', o === b));
        draw('name' in b.dataset ? rows.filter(r => (r.stateName ?? 'null') === b.dataset.name) : rows);
    }));
    draw(rows);
}
$('stateForm').addEventListener('submit', e => { e.preventDefault(); searchState(); });

// ── 세금계산서 조회
function searchList() {
    const direction = picked('l-direction');
    search('list', 'invoices/list', {
        invoiceKind: val('l-invoiceKind'), direction, issueMode: val('l-issueMode'), includeLines: val('l-includeLines'),
    }, (box, rows) => renderList(box, rows, direction), searchList);
}

function renderList(box, rows, direction) {
    box.innerHTML = `<div class="bar"><div class="sums"></div>
        <input type="search" class="search" placeholder="거래처, 승인번호 검색" aria-label="결과에서 검색"></div><div class="table-slot"></div>`;
    const draw = list => {
        const sum = key => won(list.reduce((n, r) => n + (r[key] ?? 0), 0));
        box.querySelector('.sums').innerHTML = `<span class="total">합계<b>${sum('total')}원</b></span>
            <span>공급가액<b>${sum('supply')}</b></span><span>세액<b>${sum('tax')}</b></span><span>건수<b>${list.length}</b></span>`;
        const party = direction === 'SALES' ? ['공급받는자', 'buyerName', '공급자', 'supplierName'] : ['공급자', 'supplierName', '공급받는자', 'buyerName'];
        renderTable(box.querySelector('.table-slot'), list, 1,
            `<th>작성일</th><th>${party[0]}</th><th>${party[2]}</th><th class="num">공급가액</th><th class="num">세액</th><th class="num">합계</th><th>유형</th><th>발행일</th><th>승인번호</th>`,
            r => `<tr><td>${esc(fmtDate(r.writtenOn))}</td><td class="strong">${esc(r[party[1]])}</td><td class="sub">${esc(r[party[3]])}</td>
                <td class="num">${won(r.supply)}</td><td class="num">${won(r.tax)}</td><td class="num strong">${won(r.total)}</td>
                <td>${esc(r.issueModeName)}</td><td class="sub">${esc(fmtDate(r.issuedOn))}</td><td class="sub">${esc(r.approvalNumber)}</td></tr>`);
    };
    box.querySelector('.search').addEventListener('input', e => {
        const q = e.target.value.trim().toLowerCase();
        draw(rows.filter(r => [r.supplierName, r.buyerName, r.approvalNumber].some(v => String(v ?? '').toLowerCase().includes(q))));
    });
    draw(rows);
}
$('listForm').addEventListener('submit', e => { e.preventDefault(); searchList(); });
document.querySelectorAll('input[name="l-direction"]').forEach(r => r.addEventListener('change', searchList));

// ── 시작
const now = new Date();
$('writtenOn').value = isoDay(now);
$('s-from').value = isoDay(new Date(now.getFullYear(), now.getMonth(), 1));
$('s-to').value = isoDay(now);
addLine();
renderBuyerBrief();

document.querySelectorAll('.nav button').forEach(b => b.addEventListener('click', () => showTab(b.dataset.tab)));

// 로그인 사용자 정보를 채운 뒤 첫 화면을 연다. 상태 조회가 사용자 ID를 쓰기 때문이다.
fetch('me')
    .then(res => res.ok ? res.json() : null)
    .catch(() => null)
    .then(user => {
        if (user) {
            $('buyerContact').value = user.name || '';
            $('buyerEmail').value = user.email || '';
            $('requesterId').value = $('s-requesterId').value = user.userId || '';
            $('whoName').textContent = user.name || '';
            $('whoMail').textContent = user.email || '';
            $('who').hidden = false;
            renderBuyerBrief();
        }
        const first = location.hash.slice(1);
        showTab(TABS.includes(first) ? first : 'issue');
    });
