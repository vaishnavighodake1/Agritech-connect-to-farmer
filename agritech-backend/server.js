
require("dotenv").config();

const express = require("express");
const cors = require("cors");
const bcrypt = require("bcryptjs");
const jwt = require("jsonwebtoken");
const Groq = require("groq-sdk");
const db = require("./db");

const app = express();
const port = Number(process.env.PORT) || 3000;

app.use(cors());
app.use(express.json({ limit: "10mb" }));

// Validate required configuration
if (!process.env.JWT_SECRET || process.env.JWT_SECRET.length < 32) {
    throw new Error("Set JWT_SECRET to at least 32 characters in .env");
}

const groq = process.env.GROQ_API_KEY
    ? new Groq({ apiKey: process.env.GROQ_API_KEY })
    : null;

// AUTHENTICATION
function authenticateToken(req, res, next) {
    const authHeader = req.headers.authorization;

    if (!authHeader || !authHeader.startsWith("Bearer ")) {
        return res.status(401).json({
            success: false,
            message: "Login required. Token missing."
        });
    }

    const token = authHeader.substring(7);

    jwt.verify(token, process.env.JWT_SECRET, (error, decoded) => {
        if (error) {
            return res.status(401).json({
                success: false,
                message: "Invalid or expired login token."
            });
        }

        req.user = decoded;
        next();
    });
}

function requireFarmer(req, res, next) {
    if (req.user.role !== "farmer") {
        return res.status(403).json({
            success: false,
            message: "Only farmers can access this feature."
        });
    }
    next();
}

function requireBuyer(req, res, next) {
    if (req.user.role !== "buyer") {
        return res.status(403).json({
            success: false,
            message: "Only buyers can access this feature."
        });
    }
    next();
}

function getLanguage(language) {
    return {
        mr: "Marathi",
        hi: "Hindi",
        en: "English"
    }[language] || "English";
}

// HEALTH CHECK
app.get("/api/health", async (req, res) => {
    try {
        await db.query("SELECT 1");

        return res.json({
            success: true,
            message: "KrishiSetu API and database connected"
        });
    } catch (error) {
        console.error("Health check error:", error.message);

        return res.status(500).json({
            success: false,
            message: "Database unavailable"
        });
    }
});

// REGISTER
app.post("/api/register", async (req, res) => {
    try {
        const { name, phone, password, role, language } = req.body;

        if (
            typeof name !== "string" ||
            typeof phone !== "string" ||
            typeof password !== "string" ||
            !name.trim() ||
            !/^[0-9]{10,15}$/.test(phone.trim()) ||
            password.length < 8 ||
            password.length > 72 ||
            !["farmer", "buyer"].includes(role) ||
            !["mr", "en", "hi"].includes(language)
        ) {
            return res.status(400).json({
                success: false,
                message: "Enter valid name, phone, password, role and language."
            });
        }

        const passwordHash = await bcrypt.hash(password, 12);

        const [result] = await db.execute(
            `INSERT INTO users
             (name, phone, password_hash, role, language)
             VALUES (?, ?, ?, ?, ?)`,
            [name.trim(), phone.trim(), passwordHash, role, language]
        );

        return res.status(201).json({
            success: true,
            message: "KrishiSetu registration successful",
            userId: result.insertId
        });
    } catch (error) {
        if (error.code === "ER_DUP_ENTRY") {
            return res.status(409).json({
                success: false,
                message: "This phone number is already registered"
            });
        }

        console.error("Registration error:", error.message);

        return res.status(500).json({
            success: false,
            message: "Registration failed"
        });
    }
});

// LOGIN
app.post("/api/login", async (req, res) => {
    try {
        const { phone, password } = req.body;

        if (
            typeof phone !== "string" ||
            typeof password !== "string" ||
            !/^[0-9]{10,15}$/.test(phone.trim()) ||
            !password ||
            password.length > 72
        ) {
            return res.status(400).json({
                success: false,
                message: "Valid phone number and password are required"
            });
        }

        const [rows] = await db.execute(
            `SELECT id, name, phone, password_hash, role, language
             FROM users WHERE phone = ?`,
            [phone.trim()]
        );

        if (
            rows.length === 0 ||
            !(await bcrypt.compare(password, rows[0].password_hash))
        ) {
            return res.status(401).json({
                success: false,
                message: "Invalid phone number or password"
            });
        }

        const user = rows[0];

        const token = jwt.sign(
            { userId: user.id, role: user.role },
            process.env.JWT_SECRET,
            { expiresIn: "2h" }
        );

        return res.json({
            success: true,
            message: "Login successful",
            token,
            user: {
                id: user.id,
                name: user.name,
                phone: user.phone,
                role: user.role,
                language: user.language
            }
        });
    } catch (error) {
        console.error("Login error:", error.message);

        return res.status(500).json({
            success: false,
            message: "Login failed"
        });
    }
});

// ADD PRODUCT — FARMER
app.post("/api/products", authenticateToken, requireFarmer, async (req, res) => {
    try {
        const { name, price, quantity, description } = req.body;

        const productName = typeof name === "string" ? name.trim() : "";
        const productDescription =
            typeof description === "string" ? description.trim() : "";

        const productPrice = Number(price);
        const productQuantity = Number(quantity);

        if (
            !productName ||
            productName.length > 150 ||
            !Number.isFinite(productPrice) ||
            !Number.isFinite(productQuantity) ||
            productPrice <= 0 ||
            productQuantity <= 0 ||
            productPrice > 99999999.99 ||
            productQuantity > 99999999.99 ||
            productDescription.length > 5000
        ) {
            return res.status(400).json({
                success: false,
                message: "Enter valid product details."
            });
        }

        const [result] = await db.execute(
            `INSERT INTO products
             (farmer_id, name, price, quantity, description)
             VALUES (?, ?, ?, ?, ?)`,
            [
                req.user.userId,
                productName,
                productPrice,
                productQuantity,
                productDescription
            ]
        );

        return res.status(201).json({
            success: true,
            message: "Product added successfully.",
            productId: result.insertId
        });
    } catch (error) {
        console.error("Add product error:", error.message);

        return res.status(500).json({
            success: false,
            message: "Could not add product."
        });
    }
});

// GET ALL PRODUCTS — MARKETPLACE
app.get("/api/products", async (req, res) => {
    try {
        const [rows] = await db.execute(
            `SELECT p.id, p.farmer_id, p.name, p.price,
                    p.quantity, p.description, p.created_at,
                    u.name AS farmer_name
             FROM products p
             JOIN users u ON u.id = p.farmer_id
             ORDER BY p.created_at DESC`
        );

        return res.json({ success: true, products: rows });
    } catch (error) {
        console.error("Fetch products error:", error.message);

        return res.status(500).json({
            success: false,
            message: "Could not fetch products."
        });
    }
});

// GET FARMER'S PRODUCTS
app.get("/api/products/my", authenticateToken, requireFarmer, async (req, res) => {
    try {
        const [rows] = await db.execute(
            `SELECT id, farmer_id, name, price, quantity,
                    description, created_at
             FROM products
             WHERE farmer_id = ?
             ORDER BY created_at DESC`,
            [req.user.userId]
        );

        return res.json({ success: true, products: rows });
    } catch (error) {
        console.error("My products error:", error.message);

        return res.status(500).json({
            success: false,
            message: "Could not fetch your products."
        });
    }
});

// BUYER ORDERS
app.get("/api/orders/my", authenticateToken, requireBuyer, async (req, res) => {
    try {
        const [orders] = await db.execute(
            `SELECT o.id, o.product_id, p.name AS product_name,
                    o.farmer_id, u.name AS farmer_name,
                    o.quantity, o.unit_price, o.total_amount,
                    o.status, o.created_at
             FROM orders o
             JOIN products p ON p.id = o.product_id
             JOIN users u ON u.id = o.farmer_id
             WHERE o.buyer_id = ?
             ORDER BY o.created_at DESC`,
            [req.user.userId]
        );

        return res.json({ success: true, orders });
    } catch (error) {
        console.error("Fetch buyer orders error:", error.message);

        return res.status(500).json({
            success: false,
            message: "Could not fetch orders"
        });
    }
});

// FARMER ORDERS
app.get("/api/orders/farmer", authenticateToken, requireFarmer, async (req, res) => {
    try {
        const [orders] = await db.execute(
            `SELECT o.id, o.product_id, p.name AS product_name,
                    o.buyer_id, u.name AS buyer_name,
                    o.quantity, o.unit_price, o.total_amount,
                    o.status, o.created_at
             FROM orders o
             JOIN products p ON p.id = o.product_id
             JOIN users u ON u.id = o.buyer_id
             WHERE o.farmer_id = ?
             ORDER BY o.created_at DESC`,
            [req.user.userId]
        );

        return res.json({ success: true, orders });
    } catch (error) {
        console.error("Fetch farmer orders error:", error.message);

        return res.status(500).json({
            success: false,
            message: "Could not fetch farmer orders"
        });
    }
});

// UPDATE ORDER STATUS — FARMER
app.patch(
    "/api/orders/:id/status",
    authenticateToken,
    requireFarmer,
    async (req, res) => {
        const orderId = Number(req.params.id);
        const newStatus =
            typeof req.body.status === "string"
                ? req.body.status.toLowerCase()
                : "";

        const nextStatus = {
            pending: "confirmed",
            confirmed: "shipped",
            shipped: "delivered"
        };

        if (
            !Number.isSafeInteger(orderId) ||
            orderId <= 0 ||
            !["confirmed", "shipped", "delivered"].includes(newStatus)
        ) {
            return res.status(400).json({
                success: false,
                message: "Invalid order ID or status."
            });
        }

        try {
            const [orders] = await db.execute(
                `SELECT id, status FROM orders
                 WHERE id = ? AND farmer_id = ?`,
                [orderId, req.user.userId]
            );

            if (!orders.length) {
                return res.status(404).json({
                    success: false,
                    message: "Order not found for this farmer."
                });
            }

            const currentStatus = String(orders[0].status).toLowerCase();

            if (nextStatus[currentStatus] !== newStatus) {
                return res.status(400).json({
                    success: false,
                    message: "Invalid status transition. Current status: " + currentStatus
                });
            }

            await db.execute(
                `UPDATE orders SET status = ?
                 WHERE id = ? AND farmer_id = ?`,
                [newStatus, orderId, req.user.userId]
            );

            return res.json({
                success: true,
                message: "Order status updated successfully.",
                orderId,
                status: newStatus
            });
        } catch (error) {
            console.error("Update order status error:", error.message);

            return res.status(500).json({
                success: false,
                message: "Could not update order status."
            });
        }
    }
);

// EXISTING GROQ TEXT CHATBOT
app.post("/api/chat", authenticateToken, async (req, res) => {
    try {
        const message =
            typeof req.body.message === "string"
                ? req.body.message.trim()
                : "";

        if (!message || message.length > 2000) {
            return res.status(400).json({
                success: false,
                message: "Please enter a question (maximum 2000 characters)."
            });
        }

        if (!groq) {
            return res.status(500).json({
                success: false,
                message: "AI service is not configured."
            });
        }

        const completion = await groq.chat.completions.create({
            model: "openai/gpt-oss-20b",
            messages: [
                {
                    role: "system",
                    content:
                        "You are KrishiSetu, a helpful farming assistant for Indian farmers. " +
                        "Reply in the same language as the user's question: Hindi, Marathi, or English. " +
                        "Use simple, practical language. Help with crop selection, soil, sowing seasons, " +
                        "irrigation and general farming. Never invent live weather data. For uncertain " +
                        "crop disease or pesticide advice, recommend a qualified local agricultural expert."
                },
                { role: "user", content: message }
            ],
            max_tokens: 400
        });

        const answer = completion.choices?.[0]?.message?.content?.trim();

        if (!answer) {
            return res.status(502).json({
                success: false,
                message: "AI could not generate an answer. Please try again."
            });
        }

        return res.json({ success: true, answer });
    } catch (error) {
        console.error("Groq chatbot error:", {
            status: error.status,
            code: error.code,
            message: error.message
        });

        return res.status(error.status === 429 ? 503 : 502).json({
            success: false,
            message: error.status === 429
                ? "AI request limit reached. Please try again shortly."
                : "AI service is temporarily unavailable. Please try again."
        });
    }
});

/* AGRICULTURAL EXPERT REQUEST */

app.post(
    "/api/expert-requests",
    authenticateToken,
    requireFarmer,
    async (req, res) => {
        try {
            const { cropName, problem, location, language } = req.body;

            if (
                typeof cropName !== "string" ||
                !cropName.trim() ||
                cropName.trim().length > 100 ||
                typeof problem !== "string" ||
                !problem.trim() ||
                problem.trim().length > 1000
            ) {
                return res.status(400).json({
                    success: false,
                    message: "Valid crop name and problem are required."
                });
            }

            const safeLocation =
                typeof location === "string"
                    ? location.trim().slice(0, 255)
                    : null;

            const safeLanguage =
                ["mr", "hi", "en"].includes(language)
                    ? language
                    : "mr";

            const [result] = await db.execute(
                `INSERT INTO expert_requests
                 (user_id, crop_name, problem, location, preferred_language)
                 VALUES (?, ?, ?, ?, ?)`,
                [
                    req.user.userId,
                    cropName.trim(),
                    problem.trim(),
                    safeLocation || null,
                    safeLanguage
                ]
            );

            return res.status(201).json({
                success: true,
                message: "Expert request submitted successfully.",
                requestId: result.insertId,
                status: "pending"
            });
        } catch (error) {
            console.error("Expert request error:", error.message);

            return res.status(500).json({
                success: false,
                message: "Unable to submit expert request."
            });
        }
    }
);


// NEW CROP DOCTOR — IMAGE ANALYSIS
app.post(
    "/api/expert-advice/analyze",
    authenticateToken,
    requireFarmer,
    async (req, res) => {
        try {
            const {
                imageBase64,
                imageMimeType,
                cropName,
                problem,
                analysisType,
                language
            } = req.body;

            if (
                typeof imageBase64 !== "string" ||
                !imageBase64.trim() ||
                imageBase64.length > 8_000_000
            ) {
                return res.status(400).json({
                    success: false,
                    message: "Please select a valid crop photo."
                });
            }

            const allowedTypes = [
                "image/jpeg",
                "image/png",
                "image/webp"
            ];

            if (!allowedTypes.includes(imageMimeType)) {
                return res.status(400).json({
                    success: false,
                    message: "Use a JPG, PNG or WEBP image."
                });
            }

            if (!groq) {
                return res.status(500).json({
                    success: false,
                    message: "AI service is not configured."
                });
            }

            const cleanBase64 = imageBase64.replace(
                /^data:image\/[a-zA-Z0-9.+-]+;base64,/,
                ""
            );

            if (
                !/^[A-Za-z0-9+/]*={0,2}$/.test(cleanBase64) ||
                cleanBase64.length % 4 !== 0
            ) {
                return res.status(400).json({
                    success: false,
                    message: "The image data is invalid."
                });
            }

            const safeCropName =
                typeof cropName === "string" ? cropName.slice(0, 100) : "Not provided";

            const safeProblem =
                typeof problem === "string" ? problem.slice(0, 1000) : "Not provided";

            const safeAnalysisType =
                typeof analysisType === "string"
                    ? analysisType.slice(0, 100)
                    : "General crop analysis";

            const imageUrl =
                `data:${imageMimeType};base64,${cleanBase64}`;

            const completion = await groq.chat.completions.create({
                model: "qwen/qwen3.8-27b",
                messages: [
                    {
                        role: "system",
                        content:
                            "You are KrishiSetu Crop Doctor, an agricultural information assistant " +
                            "for Indian farmers. Reply in " + getLanguage(language) +
                            " using simple language. Inspect the crop image carefully. Explain visible " +
                            "symptoms, possible causes and safe next steps. Include preventive measures. " +
                            "Do not claim certainty from an image alone, invent a diagnosis, or prescribe " +
                            "specific pesticide doses. If the image is unclear, say so. Recommend a " +
                            "qualified local agricultural officer for uncertain or serious crop problems."
                    },
                    {
                        role: "user",
                        content: [
                            {
                                type: "text",
                                text:
                                    `Crop name: ${safeCropName}\n` +
                                    `Problem described: ${safeProblem}\n` +
                                    `Analysis type: ${safeAnalysisType}\n\n` +
                                    "Please analyze this crop photo and provide practical guidance."
                            },
                            {
                                type: "image_url",
                                image_url: { url: imageUrl }
                            }
                        ]
                    }
                ],
                max_completion_tokens: 800,
                temperature: 0.3
            });

            const answer =
                completion.choices?.[0]?.message?.content?.trim();

            if (!answer) {
                return res.status(502).json({
                    success: false,
                    message: "No analysis was returned. Please try again."
                });
            }

            return res.json({ success: true, answer });
        } catch (error) {
            console.error("Crop Doctor error:", {
                status: error.status,
                code: error.code,
                message: error.message
            });

            return res.status(error.status === 429 ? 503 : 502).json({
                success: false,
                message: error.status === 429
                    ? "AI request limit reached. Try again shortly."
                    : "Crop analysis failed. Please try again."
            });
        }
    }
);

// PLACE ORDER — BUYER
app.post("/api/orders", authenticateToken, requireBuyer, async (req, res) => {
    const productId = Number(req.body.productId);
    const quantity = Number(req.body.quantity);

    if (
        !Number.isSafeInteger(productId) ||
        productId <= 0 ||
        !Number.isFinite(quantity) ||
        quantity <= 0 ||
        quantity > 99999999
    ) {
        return res.status(400).json({
            success: false,
            message: "Valid productId and positive quantity are required"
        });
    }

    let connection;

    try {
        connection = await db.getConnection();
        await connection.beginTransaction();

        const [products] = await connection.execute(
            `SELECT id, farmer_id, price, quantity
             FROM products WHERE id = ? FOR UPDATE`,
            [productId]
        );

        if (!products.length) {
            await connection.rollback();

            return res.status(404).json({
                success: false,
                message: "Product not found"
            });
        }

        const product = products[0];
        const unitPrice = Number(product.price);
        const availableQuantity = Number(product.quantity);

        if (
            !Number.isFinite(unitPrice) ||
            !Number.isFinite(availableQuantity) ||
            unitPrice <= 0 ||
            quantity > availableQuantity
        ) {
            await connection.rollback();

            return res.status(400).json({
                success: false,
                message: "Insufficient stock or invalid product price"
            });
        }

        if (Number(product.farmer_id) === Number(req.user.userId)) {
            await connection.rollback();

            return res.status(400).json({
                success: false,
                message: "You cannot order your own product"
            });
        }

        const totalAmount = Number((unitPrice * quantity).toFixed(2));

        if (!Number.isFinite(totalAmount) || totalAmount <= 0) {
            await connection.rollback();

            return res.status(400).json({
                success: false,
                message: "Invalid order total"
            });
        }

        const [orderResult] = await connection.execute(
            `INSERT INTO orders
             (customer_id, buyer_id, farmer_id, product_id,
              quantity, unit_price, total_amount, status)
             VALUES (?, ?, ?, ?, ?, ?, ?, 'pending')`,
            [
                req.user.userId,
                req.user.userId,
                product.farmer_id,
                product.id,
                quantity,
                unitPrice,
                totalAmount
            ]
        );

        await connection.execute(
            `UPDATE products SET quantity = quantity - ? WHERE id = ?`,
            [quantity, product.id]
        );

        await connection.commit();

        return res.status(201).json({
            success: true,
            message: "Order placed successfully",
            order: {
                id: orderResult.insertId,
                productId: product.id,
                quantity,
                unitPrice,
                totalAmount,
                status: "pending"
            }
        });
    } catch (error) {
        if (connection) {
            try {
                await connection.rollback();
            } catch (rollbackError) {
                console.error("Order rollback failed:", rollbackError.message);
            }
        }

        console.error("Place order error:", error.message);

        return res.status(500).json({
            success: false,
            message: "Could not place order"
        });
    } finally {
        if (connection) connection.release();
    }
});
function requireAdmin(req, res, next) {
    if (req.user?.role !== "admin") {
        return res.status(403).json({
            success: false,
            message: "Admin access required."
        });
    }

    next();
}

function requireExpert(req, res, next) {
    if (req.user?.role !== "expert") {
        return res.status(403).json({
            success: false,
            message: "Expert access required."
        });
    }

    next();
}

// START SERVER
app.listen(port, "0.0.0.0", () => {
    console.log(`KrishiSetu API running on port ${port}`);
});
