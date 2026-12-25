// Local synthetic sensor; no production detector or unattributed third-party code.
const properties = ['webdriver', 'userAgentData', 'languages', 'hardwareConcurrency'];
const api = { fingerprint: 'local-only' };
navigator['userAgent']; navigator['webdriver'];
document.cookie = 'lab_local=1; SameSite=Lax';
setTimeout(() => fetch('/api', {method:'POST', body:'loopback'}), 60);
