
const mysql = require("mysql2/promise");
require("dotenv").config();

const db = mysql.createPool({
    host: "localhost",
    port: 3306,
    user: "root",
    password: "",
    database: "agritechconnect_db",
    waitForConnections: true,
    connectionLimit: 10
});

module.exports = db;
