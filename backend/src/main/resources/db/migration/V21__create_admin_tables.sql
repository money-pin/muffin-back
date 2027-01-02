-- 운영진용 관리자 계정과 변경 이력. 앱 회원(member)과 분리한다.
-- action·target_type은 briefing과 같은 이유로 enum 대신 varchar로 둔다.

CREATE TABLE `admin` (
  `admin_id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `login_id` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `password_hash` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `name` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `enabled` bit(1) NOT NULL,
  `refresh_token_hash` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `failed_login_count` int NOT NULL,
  `locked_until` datetime(6) DEFAULT NULL,
  `last_login_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`admin_id`),
  UNIQUE KEY `uk_admin_login_id` (`login_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `admin_audit_log` (
  `admin_audit_log_id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `admin_id` bigint NOT NULL,
  `action` varchar(30) COLLATE utf8mb4_unicode_ci NOT NULL,
  `target_type` varchar(30) COLLATE utf8mb4_unicode_ci NOT NULL,
  `target_id` bigint DEFAULT NULL,
  `before_data` text COLLATE utf8mb4_unicode_ci,
  `after_data` text COLLATE utf8mb4_unicode_ci,
  PRIMARY KEY (`admin_audit_log_id`),
  KEY `idx_admin_audit_log_target` (`target_type`,`target_id`),
  KEY `idx_admin_audit_log_created` (`created_at`),
  CONSTRAINT `fk_admin_audit_log_admin` FOREIGN KEY (`admin_id`) REFERENCES `admin` (`admin_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
