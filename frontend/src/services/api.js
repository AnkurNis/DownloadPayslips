import axios from 'axios';

const BASE_URL = (import.meta.env.VITE_API_URL || '') + '/api/payslip';
const api = axios.create({ baseURL: BASE_URL });

export const parseExcel = async (file) => {
  const form = new FormData();
  form.append('file', file);
  const { data } = await api.post('/parse', form, { timeout: 60000 });
  return data;
};

export const generateSingle = async (payload) => {
  const { data } = await api.post('/generate', payload, {
    responseType: 'blob', timeout: 30000,
  });
  return data;
};

export const generateBulkZipFromExcel = async (file, companyInfo, onProgress) => {
  const form = new FormData();
  form.append('file', file);
  Object.entries(companyInfo).forEach(([k, v]) => form.append(k, v ?? ''));
  const apiBase = (import.meta.env.VITE_API_URL || '') + '/api/payslip';
  const response = await fetch(`${apiBase}/generate-bulk-excel`, {
    method: 'POST', body: form,
  });
  if (!response.ok) throw new Error(`Server error: ${response.status}`);
  const reader = response.body.getReader();
  const chunks = [];
  let received = 0;
  while (true) {
    const { done, value } = await reader.read();
    if (done) break;
    chunks.push(value);
    received += value.length;
    if (onProgress) onProgress(received);
  }
  return new Blob(chunks, { type: 'application/zip' });
};

/**
 * Sends payslip emails via SSE streaming.
 *
 * The backend sends one SSE event per employee immediately after each
 * email completes. This function reads the stream and fires callbacks
 * so the UI updates each card in real time.
 *
 * SSE format from Spring:
 *   event:sent\ndata:0:John Smith\n\n
 *   event:failed\ndata:1:Jane Doe\n\n
 *   event:done\ndata:sent:5,skipped:2,failed:1\n\n
 *
 * onEvent(type, index, name) — fires per employee
 * onDone({ sent, skipped, failed }) — fires once at end
 */
export const sendPayslipEmailsSSE = async (file, companyInfo, onEvent, onDone) => {
  const form = new FormData();
  form.append('file', file);
  Object.entries(companyInfo).forEach(([k, v]) => form.append(k, v ?? ''));

  const apiBase = (import.meta.env.VITE_API_URL || '') + '/api/payslip';
  const response = await fetch(`${apiBase}/send-emails`, {
    method: 'POST',
    body: form,
  });

  if (!response.ok) throw new Error(`Server error: ${response.status}`);

  const reader  = response.body.getReader();
  const decoder = new TextDecoder('utf-8');
  let   buffer  = '';

  while (true) {
    const { done, value } = await reader.read();
    if (done) break;

    // Append decoded chunk to buffer
    buffer += decoder.decode(value, { stream: true });

    // Process all complete SSE messages (separated by \n\n)
    // Keep looping in case multiple events arrived in one chunk
    let boundary;
    while ((boundary = buffer.indexOf('\n\n')) !== -1) {
      const message = buffer.slice(0, boundary);
      buffer = buffer.slice(boundary + 2);

      if (!message.trim()) continue;

      // Parse the SSE message lines
      let eventName = 'message';
      let eventData = '';

      for (const line of message.split('\n')) {
        const trimmed = line.trim();

        // Handle both "event:name" and "event: name" formats
        if (trimmed.startsWith('event:')) {
          eventName = trimmed.slice(6).trim();
        } else if (trimmed.startsWith('data:')) {
          eventData = trimmed.slice(5).trim();
        }
      }

      if (!eventData) continue;

      console.log('[SSE]', eventName, eventData); // debug — visible in browser console

      if (eventName === 'done') {
        // Parse "sent:N,skipped:N,failed:N"
        const totals = {};
        eventData.split(',').forEach(pair => {
          const [k, v] = pair.split(':');
          if (k && v) totals[k.trim()] = parseInt(v.trim(), 10);
        });
        onDone({
          sent:    totals.sent    || 0,
          skipped: totals.skipped || 0,
          failed:  totals.failed  || 0,
        });
      } else if (['sent', 'failed', 'skipped'].includes(eventName)) {
        // Parse "index:employeeName"
        const colonPos = eventData.indexOf(':');
        if (colonPos === -1) continue;
        const idx  = parseInt(eventData.slice(0, colonPos), 10);
        const name = eventData.slice(colonPos + 1);
        if (!isNaN(idx)) {
          onEvent(eventName, idx, name);
        }
      }
    }
  }
};

export const downloadBlob = (blob, filename) => {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url; a.download = filename; a.click();
  URL.revokeObjectURL(url);
};
