// Hentar "på plass no"-delen på nytt kvart 30. sekund, utan å laste heile sida.
(function () {
    const section = document.getElementById('now');
    if (!section) return;
    const url = section.dataset.refresh;
    setInterval(async () => {
        try {
            const res = await fetch(url, { headers: { 'X-Requested-With': 'fetch' } });
            if (res.redirected || !res.ok) { location.reload(); return; } // t.d. utlogga
            const html = await res.text();
            document.getElementById('now').outerHTML = html;
        } catch (e) { /* nettet er nede, prøv att neste gong */ }
    }, 30000);
})();
