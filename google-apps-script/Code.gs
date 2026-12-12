/**
 * Notch — Google Sheets Sync Web App (Option 1: Zero-OAuth Two-Phone Sync)
 *
 * SETUP (takes ~2 minutes, done once):
 * 1. Create a Google Sheet in Google Drive and share it with your partner/co-parent.
 * 2. In the Sheet menu, open: Extensions -> Apps Script.
 * 3. Delete the placeholder code, paste this entire file, and save.
 * 4. Set your passphrase:
 *    - Either click Project Settings (gear icon) -> Script Properties -> Add property:
 *        Property: NOTCH_SECRET
 *        Value:    <your-chosen-passphrase>
 *    - OR replace CHANGE_ME_BEFORE_DEPLOYING below with your passphrase.
 * 5. Click Deploy -> New deployment -> Select type: Web app:
 *    - Description: Notch Sync
 *    - Execute as: Me
 *    - Who has access: Anyone
 * 6. Authorize once when Google prompts you, then copy the Web App URL (ends in /exec).
 * 7. Paste the URL + passphrase into Notch -> Settings on Phone A, then scan the QR code
 *    from Phone B's camera to pair instantly.
 *
 * BULK LOADING EXISTING DATA:
 * Run `initializeTabs` once from the Apps Script toolbar (or sync once from Notch) to create
 * the `Summary`, `Children`, and `Entries` tabs. Then paste your kids' historical rows directly
 * into `Children` and `Entries`:
 * - In `Children`: fill `name`, `birthDateIso` (YYYY-MM-DD), and optional `sex` (FEMALE/MALE/UNSPECIFIED).
 *   Leave `id` and timestamps blank — Notch will fill them automatically on the next sync!
 * - In `Entries`: fill `childName` (matching `Children.name`), `dateIso` (YYYY-MM-DD), and any
 *   combination of `heightIn`, `weightLb`, `inseamIn`, `clothingSize`, `shoeSize`, `nextPurchaseSpec`, `note`.
 *   Leave `id`, `childId`, and timestamps blank — Notch resolves `childName` -> `childId` automatically!
 */

const FALLBACK_SECRET = 'CHANGE_ME_BEFORE_DEPLOYING';

const SHEET_SUMMARY = 'Summary';
const SHEET_CHILDREN = 'Children';
const SHEET_ENTRIES = 'Entries';

const SUMMARY_HEADERS = [
  'Name',
  'Birthdate',
  'Age',
  'Height',
  'Approx Height %ile',
  'Weight',
  'Approx Weight %ile',
  'Inseam',
  'Clothing Size',
  'Recommended Size',
  'Shoe Size',
  'Next Purchase',
  'Alerts'
];

const CHILDREN_HEADERS = [
  'id',
  'name',
  'birthDateIso',
  'sex',
  'snoozedClothingUntilIso',
  'snoozedShoeUntilIso',
  'createdAtEpochMs',
  'updatedAtEpochMs',
  'deletedAtEpochMs'
];

const ENTRIES_HEADERS = [
  'id',
  'childId',
  'childName',
  'dateIso',
  'heightIn',
  'weightLb',
  'inseamIn',
  'clothingSize',
  'clothingSizeAuto',
  'shoeSize',
  'nextPurchaseSpec',
  'nextPurchaseCompleted',
  'note',
  'createdAtEpochMs',
  'updatedAtEpochMs',
  'deletedAtEpochMs'
];

/**
 * Optional helper you can run from the Apps Script editor toolbar to pre-create
 * the formatted Summary, Children, and Entries tabs for bulk pasting.
 */
function initializeTabs() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  ensureSheetWithHeaders_(ss, SHEET_SUMMARY, SUMMARY_HEADERS);
  ensureSheetWithHeaders_(ss, SHEET_CHILDREN, CHILDREN_HEADERS);
  ensureSheetWithHeaders_(ss, SHEET_ENTRIES, ENTRIES_HEADERS);
}

function doGet() {
  return jsonResponse_({
    ok: true,
    app: 'Notch',
    schemaVersion: 1,
    message: 'Notch Google Sheets sync endpoint is active. Use POST with your secret passphrase.'
  });
}

function doPost(e) {
  const lock = LockService.getScriptLock();
  lock.waitLock(25000);
  try {
    const raw = (e && e.postData && e.postData.contents) ? e.postData.contents : '{}';
    const payload = JSON.parse(raw);

    const expectedSecret = getConfiguredSecret_();
    if (!expectedSecret || expectedSecret === 'CHANGE_ME_BEFORE_DEPLOYING') {
      return jsonResponse_({
        ok: false,
        error: 'Passphrase not configured. Set NOTCH_SECRET in Script Properties or update FALLBACK_SECRET.'
      });
    }

    if (!payload.secret || String(payload.secret) !== expectedSecret) {
      return jsonResponse_({
        ok: false,
        error: 'Invalid passphrase.'
      });
    }

    const ss = SpreadsheetApp.getActiveSpreadsheet();
    const action = String(payload.action || 'pull').toLowerCase();

    if (action === 'pull' || action === 'ping') {
      const doc = readDocumentFromSheets_(ss);
      return jsonResponse_({
        ok: true,
        sheetName: ss.getName(),
        document: doc
      });
    }

    if (action === 'push') {
      const doc = payload.document;
      if (!doc) {
        return jsonResponse_({ ok: false, error: 'Missing document in push payload.' });
      }
      writeDocumentToSheets_(ss, doc);
      return jsonResponse_({
        ok: true,
        sheetName: ss.getName(),
        updatedAtEpochMs: Date.now()
      });
    }

    return jsonResponse_({ ok: false, error: 'Unsupported action: ' + action });
  } catch (err) {
    return jsonResponse_({
      ok: false,
      error: err && err.message ? err.message : String(err)
    });
  } finally {
    lock.releaseLock();
  }
}

function getConfiguredSecret_() {
  const props = PropertiesService.getScriptProperties();
  const fromProp = props.getProperty('NOTCH_SECRET');
  if (fromProp && fromProp.trim().length > 0) {
    return fromProp.trim();
  }
  return FALLBACK_SECRET;
}

function ensureSheetWithHeaders_(ss, name, headers) {
  let sheet = ss.getSheetByName(name);
  if (!sheet) {
    sheet = ss.insertSheet(name);
  }
  if (sheet.getLastRow() === 0) {
    sheet.getRange(1, 1, 1, headers.length).setValues([headers]);
    const headerRange = sheet.getRange(1, 1, 1, headers.length);
    headerRange.setFontWeight('bold');
    headerRange.setBackground('#F2ECE2');
    headerRange.setFontColor('#1E1B18');
    sheet.setFrozenRows(1);
  }
  return sheet;
}

function readDocumentFromSheets_(ss) {
  ensureSheetWithHeaders_(ss, SHEET_SUMMARY, SUMMARY_HEADERS);
  const childrenSheet = ensureSheetWithHeaders_(ss, SHEET_CHILDREN, CHILDREN_HEADERS);
  const entriesSheet = ensureSheetWithHeaders_(ss, SHEET_ENTRIES, ENTRIES_HEADERS);

  const now = Date.now();
  const children = [];
  const childIdByLowerName = {};

  // Read & auto-hydrate manually pasted rows in Children
  const childRows = readRowsAsObjects_(childrenSheet, CHILDREN_HEADERS);
  let childrenHydrated = false;
  const updatedChildRows = [];

  for (let i = 0; i < childRows.length; i++) {
    const r = childRows[i];
    const name = toTrimmedString_(r.name);
    const birthDateIso = toIsoDate_(r.birthDateIso);
    if (!name && !toTrimmedString_(r.id)) continue;

    let id = toTrimmedString_(r.id);
    if (!id) {
      id = Utilities.getUuid();
      childrenHydrated = true;
    }
    const sex = toTrimmedString_(r.sex) || 'UNSPECIFIED';
    const created = toLongOrNull_(r.createdAtEpochMs) || now;
    const updated = toLongOrNull_(r.updatedAtEpochMs) || now;
    if (!toLongOrNull_(r.createdAtEpochMs) || !toLongOrNull_(r.updatedAtEpochMs)) {
      childrenHydrated = true;
    }
    const deleted = toLongOrNull_(r.deletedAtEpochMs);

    const childObj = {
      id: id,
      name: name || 'Child',
      birthDateIso: birthDateIso || formatDateIso_(new Date()),
      sex: sex.toUpperCase(),
      snoozedClothingUntilIso: toIsoDate_(r.snoozedClothingUntilIso),
      snoozedShoeUntilIso: toIsoDate_(r.snoozedShoeUntilIso),
      createdAtEpochMs: created,
      updatedAtEpochMs: updated,
      updatedAtIso: new Date(updated).toISOString(),
      deletedAtEpochMs: deleted
    };

    children.push(childObj);
    if (!deleted && childObj.name) {
      childIdByLowerName[childObj.name.toLowerCase()] = childObj.id;
    }

    updatedChildRows.push([
      childObj.id,
      childObj.name,
      childObj.birthDateIso,
      childObj.sex,
      childObj.snoozedClothingUntilIso || '',
      childObj.snoozedShoeUntilIso || '',
      childObj.createdAtEpochMs,
      childObj.updatedAtEpochMs,
      childObj.deletedAtEpochMs || ''
    ]);
  }

  if (childrenHydrated && updatedChildRows.length > 0) {
    rewriteRows_(childrenSheet, CHILDREN_HEADERS, updatedChildRows);
  }

  // Read & auto-hydrate manually pasted rows in Entries (resolves childName -> childId!)
  const entryRows = readRowsAsObjects_(entriesSheet, ENTRIES_HEADERS);
  let entriesHydrated = false;
  const entries = [];
  const updatedEntryRows = [];
  const childNameById = {};
  children.forEach(function (c) {
    childNameById[c.id] = c.name;
  });

  for (let i = 0; i < entryRows.length; i++) {
    const r = entryRows[i];
    let childId = toTrimmedString_(r.childId);
    const childName = toTrimmedString_(r.childName);
    if (!childId && childName && childIdByLowerName[childName.toLowerCase()]) {
      childId = childIdByLowerName[childName.toLowerCase()];
      entriesHydrated = true;
    }
    if (!childId) continue;

    let id = toTrimmedString_(r.id);
    if (!id) {
      id = Utilities.getUuid();
      entriesHydrated = true;
    }
    const dateIso = toIsoDate_(r.dateIso) || formatDateIso_(new Date());
    const created = toLongOrNull_(r.createdAtEpochMs) || now;
    const updated = toLongOrNull_(r.updatedAtEpochMs) || now;
    if (!toLongOrNull_(r.createdAtEpochMs) || !toLongOrNull_(r.updatedAtEpochMs)) {
      entriesHydrated = true;
    }

    const entryObj = {
      id: id,
      childId: childId,
      dateIso: dateIso,
      heightIn: toNumberOrNull_(r.heightIn),
      weightLb: toNumberOrNull_(r.weightLb),
      inseamIn: toNumberOrNull_(r.inseamIn),
      clothingSize: toTrimmedString_(r.clothingSize) || null,
      clothingSizeAuto: toBoolean_(r.clothingSizeAuto),
      shoeSize: toTrimmedString_(r.shoeSize) || null,
      note: toTrimmedString_(r.note) || null,
      nextPurchaseSpec: toTrimmedString_(r.nextPurchaseSpec) || null,
      nextPurchaseCompleted: toBoolean_(r.nextPurchaseCompleted),
      createdAtEpochMs: created,
      updatedAtEpochMs: updated,
      updatedAtIso: new Date(updated).toISOString(),
      deletedAtEpochMs: toLongOrNull_(r.deletedAtEpochMs)
    };

    entries.push(entryObj);
    updatedEntryRows.push([
      entryObj.id,
      entryObj.childId,
      childNameById[entryObj.childId] || childName || '',
      entryObj.dateIso,
      entryObj.heightIn !== null ? entryObj.heightIn : '',
      entryObj.weightLb !== null ? entryObj.weightLb : '',
      entryObj.inseamIn !== null ? entryObj.inseamIn : '',
      entryObj.clothingSize || '',
      entryObj.clothingSizeAuto,
      entryObj.shoeSize || '',
      entryObj.nextPurchaseSpec || '',
      entryObj.nextPurchaseCompleted,
      entryObj.note || '',
      entryObj.createdAtEpochMs,
      entryObj.updatedAtEpochMs,
      entryObj.deletedAtEpochMs || ''
    ]);
  }

  if (entriesHydrated && updatedEntryRows.length > 0) {
    rewriteRows_(entriesSheet, ENTRIES_HEADERS, updatedEntryRows);
  }

  return {
    schemaVersion: 1,
    app: 'Notch',
    canonicalUnits: 'imperial',
    updatedAtIso: new Date(now).toISOString(),
    updatedAtEpochMs: now,
    exportedByDeviceId: 'google-sheets',
    latestSummary: [],
    children: children,
    entries: entries
  };
}

function writeDocumentToSheets_(ss, doc) {
  const summarySheet = ensureSheetWithHeaders_(ss, SHEET_SUMMARY, SUMMARY_HEADERS);
  const childrenSheet = ensureSheetWithHeaders_(ss, SHEET_CHILDREN, CHILDREN_HEADERS);
  const entriesSheet = ensureSheetWithHeaders_(ss, SHEET_ENTRIES, ENTRIES_HEADERS);

  const children = doc.children || [];
  const entries = doc.entries || [];
  const summaries = doc.latestSummary || [];

  const childNameById = {};
  children.forEach(function (c) {
    childNameById[c.id] = c.name || '';
  });

  // 1. Summary tab (human-readable dashboard)
  const summaryRows = summaries.map(function (s) {
    return [
      s.name || '',
      s.birthDate || '',
      s.age || '',
      s.height || '',
      s.approxHeightPercentile || '',
      s.weight || '',
      s.approxWeightPercentile || '',
      s.inseam || '',
      s.clothingSize || '',
      s.recommendedClothingSize || '',
      s.shoeSize || '',
      s.nextPurchase || '',
      Array.isArray(s.alerts) ? s.alerts.join(' | ') : ''
    ];
  });
  rewriteRows_(summarySheet, SUMMARY_HEADERS, summaryRows);

  // 2. Children tab
  const childRows = children.map(function (c) {
    return [
      c.id || '',
      c.name || '',
      c.birthDateIso || '',
      c.sex || 'UNSPECIFIED',
      c.snoozedClothingUntilIso || '',
      c.snoozedShoeUntilIso || '',
      c.createdAtEpochMs || '',
      c.updatedAtEpochMs || '',
      c.deletedAtEpochMs || ''
    ];
  });
  rewriteRows_(childrenSheet, CHILDREN_HEADERS, childRows);

  // 3. Entries tab
  const entryRows = entries.map(function (entry) {
    return [
      entry.id || '',
      entry.childId || '',
      childNameById[entry.childId] || '',
      entry.dateIso || '',
      entry.heightIn != null ? entry.heightIn : '',
      entry.weightLb != null ? entry.weightLb : '',
      entry.inseamIn != null ? entry.inseamIn : '',
      entry.clothingSize || '',
      Boolean(entry.clothingSizeAuto),
      entry.shoeSize || '',
      entry.nextPurchaseSpec || '',
      Boolean(entry.nextPurchaseCompleted),
      entry.note || '',
      entry.createdAtEpochMs || '',
      entry.updatedAtEpochMs || '',
      entry.deletedAtEpochMs || ''
    ];
  });
  rewriteRows_(entriesSheet, ENTRIES_HEADERS, entryRows);
}

function readRowsAsObjects_(sheet, fallbackHeaders) {
  const lastRow = sheet.getLastRow();
  const lastCol = Math.max(sheet.getLastColumn(), fallbackHeaders.length);
  if (lastRow < 2) return [];

  const values = sheet.getRange(1, 1, lastRow, lastCol).getValues();
  const headers = values[0].map(function (h) { return String(h || '').trim(); });
  const result = [];

  for (let r = 1; r < values.length; r++) {
    const row = values[r];
    let hasData = false;
    const obj = {};
    for (let c = 0; c < headers.length; c++) {
      const key = headers[c];
      if (!key) continue;
      const val = row[c];
      if (val !== '' && val !== null && val !== undefined) {
        hasData = true;
      }
      obj[key] = val;
    }
    if (hasData) result.push(obj);
  }
  return result;
}

function rewriteRows_(sheet, headers, rows) {
  sheet.clearContents();
  sheet.getRange(1, 1, 1, headers.length).setValues([headers]);
  const headerRange = sheet.getRange(1, 1, 1, headers.length);
  headerRange.setFontWeight('bold');
  headerRange.setBackground('#F2ECE2');
  headerRange.setFontColor('#1E1B18');
  sheet.setFrozenRows(1);

  if (rows.length > 0) {
    const range = sheet.getRange(2, 1, rows.length, headers.length);
    range.setValues(rows);
  }
}

function toTrimmedString_(v) {
  if (v === null || v === undefined) return '';
  return String(v).trim();
}

function toNumberOrNull_(v) {
  if (v === '' || v === null || v === undefined) return null;
  const n = Number(v);
  return isNaN(n) ? null : n;
}

function toLongOrNull_(v) {
  const n = toNumberOrNull_(v);
  return n === null ? null : Math.round(n);
}

function toBoolean_(v) {
  if (typeof v === 'boolean') return v;
  const s = toTrimmedString_(v).toLowerCase();
  return s === 'true' || s === 'yes' || s === '1';
}

function toIsoDate_(v) {
  if (v === '' || v === null || v === undefined) return null;
  if (Object.prototype.toString.call(v) === '[object Date]' && !isNaN(v.getTime())) {
    return formatDateIso_(v);
  }
  const s = String(v).trim();
  if (/^\d{4}-\d{2}-\d{2}$/.test(s)) return s;
  const parsed = new Date(s);
  if (!isNaN(parsed.getTime())) {
    return formatDateIso_(parsed);
  }
  return null;
}

function formatDateIso_(date) {
  const tz = Session.getScriptTimeZone() || 'UTC';
  return Utilities.formatDate(date, tz, 'yyyy-MM-dd');
}

function jsonResponse_(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}
