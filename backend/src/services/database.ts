import mysql from 'mysql2/promise';

const pool = mysql.createPool({
  host: process.env.MYSQL_HOST || 'localhost',
  user: process.env.MYSQL_USER || 'safekids',
  password: process.env.MYSQL_PASSWORD || 'safekids123',
  database: process.env.MYSQL_DATABASE || 'safekids',
  waitForConnections: true,
  connectionLimit: 10,
});

export async function query(sql: string, params?: any[]) {
  const [rows] = await pool.execute(sql, params);
  return rows;
}

export async function getOne(sql: string, params?: any[]) {
  const rows = await query(sql, params) as any[];
  return rows.length > 0 ? rows[0] : null;
}

export default pool;