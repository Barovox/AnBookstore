// Report chart (Chart.js). Data: GET /api/v1/reports/categories?from=...&to=...&categoryId=...
document.addEventListener('DOMContentLoaded', function () {
    const canvas = document.getElementById('categoryChart');
    if (!canvas) {
        return;
    }

    const loadingBox = document.getElementById('chartLoading');
    const emptyBox = document.getElementById('chartEmpty');
    const errorBox = document.getElementById('chartError');

    // Build query params from the canvas data-* attributes
    const params = new URLSearchParams({ from: canvas.dataset.from, to: canvas.dataset.to });
    if (canvas.dataset.categoryId) {
        params.append('categoryId', canvas.dataset.categoryId);
    }

    fetch(canvas.dataset.apiUrl + '?' + params.toString(), { headers: { Accept: 'application/json' } })
        .then(function (response) {
            if (!response.ok) {
                throw new Error('HTTP ' + response.status);
            }
            return response.json();
        })
        .then(function (rows) {
            loadingBox.classList.add('d-none');

            if (rows.length === 0) {
                emptyBox.classList.remove('d-none');
                canvas.classList.add('d-none');
                return;
            }

            // Bars = quantity, line = revenue
            new Chart(canvas, {
                data: {
                    labels: rows.map(function (row) { return row.categoryName; }),
                    datasets: [
                        {
                            type: 'bar',
                            label: 'Số lượng bán (cuốn)',
                            data: rows.map(function (row) { return row.units; }),
                            backgroundColor: 'rgba(13, 110, 253, 0.7)',
                            yAxisID: 'yUnits'
                        },
                        {
                            type: 'line',
                            label: 'Doanh thu (đ)',
                            data: rows.map(function (row) { return row.revenue; }),
                            borderColor: 'rgb(25, 135, 84)',
                            backgroundColor: 'rgb(25, 135, 84)',
                            yAxisID: 'yRevenue'
                        }
                    ]
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    scales: {
                        yUnits: { type: 'linear', position: 'left', beginAtZero: true,
                            title: { display: true, text: 'Cuốn' } },
                        yRevenue: { type: 'linear', position: 'right', beginAtZero: true,
                            grid: { drawOnChartArea: false }, title: { display: true, text: 'VNĐ' } }
                    }
                }
            });
        })
        .catch(function () {
            loadingBox.classList.add('d-none');
            errorBox.classList.remove('d-none');
        });
});
