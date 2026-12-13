-- Intelligent Daily Schedule Optimizer - MySQL Database Schema
CREATE DATABASE IF NOT EXISTS schedule_opt_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE schedule_opt_db;

-- 1. Users table: stores user account details and preferred daily work hours
CREATE TABLE IF NOT EXISTS users (
    id INT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    username VARCHAR(50) NOT NULL UNIQUE,
    email VARCHAR(120) NOT NULL UNIQUE,
    password_hash VARCHAR(128) NOT NULL,
    salt VARCHAR(64) NOT NULL,
    work_start_time TIME NOT NULL DEFAULT '09:00:00',
    work_end_time TIME NOT NULL DEFAULT '21:00:00',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- 2. Tasks table: stores daily tasks, priorities, deadlines, and completion estimates
CREATE TABLE IF NOT EXISTS tasks (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    title VARCHAR(150) NOT NULL,
    description TEXT,
    category VARCHAR(50) NOT NULL DEFAULT 'General',
    priority ENUM('HIGH', 'MEDIUM', 'LOW') NOT NULL DEFAULT 'MEDIUM',
    deadline DATETIME NOT NULL,
    estimated_minutes INT NOT NULL DEFAULT 30,
    status ENUM('PENDING', 'COMPLETED') NOT NULL DEFAULT 'PENDING',
    completed_at DATETIME NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_tasks_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_tasks_user_status (user_id, status),
    INDEX idx_tasks_deadline (deadline)
) ENGINE=InnoDB;

-- 3. Schedules table: stores generated daily optimized schedule metadata
CREATE TABLE IF NOT EXISTS schedules (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    schedule_date DATE NOT NULL,
    work_start TIME NOT NULL,
    work_end TIME NOT NULL,
    total_tasks INT NOT NULL DEFAULT 0,
    scheduled_minutes INT NOT NULL DEFAULT 0,
    overflow_tasks INT NOT NULL DEFAULT 0,
    generated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_schedules_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    UNIQUE KEY uk_user_schedule_date (user_id, schedule_date)
) ENGINE=InnoDB;

-- 4. Schedule items table: stores automatically arranged time blocks for each schedule
CREATE TABLE IF NOT EXISTS schedule_items (
    id INT AUTO_INCREMENT PRIMARY KEY,
    schedule_id INT NOT NULL,
    task_id INT NOT NULL,
    slot_order INT NOT NULL,
    planned_start TIME NULL,
    planned_end TIME NULL,
    optimization_score DOUBLE NOT NULL DEFAULT 0.0,
    is_overflow TINYINT(1) NOT NULL DEFAULT 0,
    status_note VARCHAR(255) NULL,
    CONSTRAINT fk_items_schedule FOREIGN KEY (schedule_id) REFERENCES schedules(id) ON DELETE CASCADE,
    CONSTRAINT fk_items_task FOREIGN KEY (task_id) REFERENCES tasks(id) ON DELETE CASCADE,
    INDEX idx_items_schedule_order (schedule_id, slot_order)
) ENGINE=InnoDB;
