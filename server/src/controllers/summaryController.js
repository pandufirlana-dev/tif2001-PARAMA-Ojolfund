const pool = require('../config/db');
const serverError = require('../utils/serverError');
const { parseDateRange } = require('../utils/query');

// Server cloud berjalan di UTC, sedangkan "hari ini" driver mengikuti WIB.
const WIB_DATE = "(occurred_at AT TIME ZONE 'Asia/Jakarta')::date";
const TODAY_WIB = "(NOW() AT TIME ZONE 'Asia/Jakarta')::date";

const PLATFORM_NAMES = { gojek: 'GoRide', grab: 'GrabBike', maxim: 'Maxim', lainnya: 'Lainnya' };

// GET /transactions/summary?date_from=&date_to=  (tanpa parameter: hari ini WIB)
// Jika hanya date_from diisi, ringkasannya untuk satu hari itu.
const getSummary = async (req, res) => {
  const range = parseDateRange(req.query);
  if (range.error) return res.status(400).json({ message: range.error });

  const rangeSql = `${WIB_DATE} >= COALESCE($2::date, ${TODAY_WIB})
    AND ${WIB_DATE} <= COALESCE($3::date, $2::date, ${TODAY_WIB})`;
  const params = [req.user.id, range.dateFrom, range.dateTo];

  try {
    const totals = await pool.query(
      `SELECT
         COALESCE(SUM(amount) FILTER (WHERE type = 'income'), 0)::bigint AS income_gross,
         COALESCE(SUM(ROUND(amount * commission_percent / 100.0))
           FILTER (WHERE type = 'income'), 0)::bigint AS commission_total,
         COALESCE(SUM(amount) FILTER (WHERE type = 'expense'), 0)::bigint AS expense_total,
         (COUNT(*) FILTER (WHERE type = 'income'))::int AS income_count,
         (COUNT(*) FILTER (WHERE type = 'expense'))::int AS expense_count
       FROM transactions
       WHERE user_id = $1 AND ${rangeSql}`,
      params,
    );
    const byCategory = await pool.query(
      `SELECT type, category, COUNT(*)::int AS count, SUM(amount)::bigint AS total
       FROM transactions
       WHERE user_id = $1 AND ${rangeSql}
       GROUP BY type, category
       ORDER BY total DESC`,
      params,
    );
    const byPlatform = await pool.query(
      `SELECT COALESCE(platform, 'lainnya') AS platform,
              COUNT(*)::int AS trips,
              SUM(amount)::bigint AS gross,
              SUM(amount - ROUND(amount * commission_percent / 100.0))::bigint AS net
       FROM transactions
       WHERE user_id = $1 AND type = 'income' AND ${rangeSql}
       GROUP BY COALESCE(platform, 'lainnya')
       ORDER BY net DESC`,
      params,
    );

    const row = totals.rows[0];
    const incomeGross = Number(row.income_gross);
    const commissionTotal = Number(row.commission_total);
    const expenseTotal = Number(row.expense_total);
    const incomeNet = incomeGross - commissionTotal;

    const categories = byCategory.rows.map((item) => ({
      type: item.type,
      category: item.category,
      count: Number(item.count),
      total: Number(item.total),
    }));
    const costOf = (category) =>
      categories
        .filter((item) => item.type === 'expense' && item.category === category)
        .reduce((sum, item) => sum + item.total, 0);

    const platformRows = byPlatform.rows.map((item) => ({
      platform: item.platform,
      name: PLATFORM_NAMES[item.platform] || item.platform,
      trips: Number(item.trips),
      gross: Number(item.gross),
      net: Number(item.net),
    }));
    const totalPlatformNet = platformRows.reduce((sum, item) => sum + item.net, 0);

    return res.status(200).json({
      data: {
        period: { date_from: range.dateFrom, date_to: range.dateTo },
        income_gross: incomeGross,
        commission_total: commissionTotal,
        income_net: incomeNet,
        expense_total: expenseTotal,
        profit: incomeNet - expenseTotal,
        income_count: Number(row.income_count),
        expense_count: Number(row.expense_count),
        fuel_cost: costOf('bbm'),
        parking_cost: costOf('parkir'),
        by_platform: platformRows.map((item) => ({
          ...item,
          share_percent:
            totalPlatformNet > 0 ? Math.round((item.net / totalPlatformNet) * 1000) / 10 : 0,
        })),
        by_category: categories,
      },
    });
  } catch (err) {
    return serverError(res, err);
  }
};

module.exports = { getSummary };
