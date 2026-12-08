-- Users table for admin and HR
CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(255) UNIQUE NOT NULL,
    password VARCHAR(255) NOT NULL,
    role VARCHAR(50) NOT NULL
);

-- Employees table
CREATE TABLE IF NOT EXISTS employees (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id VARCHAR(255) UNIQUE NOT NULL,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) UNIQUE NOT NULL,
    designation VARCHAR(255),
    department VARCHAR(255),
    phone_number VARCHAR(20),
    permanent_address TEXT,
    residential_address TEXT,
    emergency_contact VARCHAR(255),
    annual_salary DOUBLE,
    photo_url VARCHAR(255),
    date_of_joining DATE,
    password VARCHAR(255) NOT NULL,
    last_login_date TIMESTAMP
);

-- Address table for employee addresses
CREATE TABLE IF NOT EXISTS addresses (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id BIGINT,
    address_type VARCHAR(50),
    street VARCHAR(255),
    city VARCHAR(255),
    state VARCHAR(255),
    postal_code VARCHAR(20),
    country VARCHAR(255),
    FOREIGN KEY (employee_id) REFERENCES employees(id)
);
