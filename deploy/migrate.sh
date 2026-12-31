#!/usr/bin/env bash
set -euo pipefail

# 默认连接容器内网；测试可换到一套独立数据库和迁移目录。
db_host=${MIGRATION_DB_HOST:-db}
db_port=${MIGRATION_DB_PORT:-3306}
secret_dir=${MIGRATION_SECRET_DIR:-/run/secrets}
migration_dir=${MIGRATION_DIR:-/opt/kezuojian/migrations}

# 客户端凭据只留在临时文件中。
umask 077
config=$(mktemp)
trap 'rm -f "$config"' EXIT
root_password=$(cat "$secret_dir/mysql_root_password")
app_password=$(cat "$secret_dir/db_password")
if [[ ! $root_password =~ ^[A-Za-z0-9_+=/-]{24,}$ || ! $app_password =~ ^[A-Za-z0-9_+=/-]{24,}$ ]]; then
    echo '数据库密码格式无效，请按 Docker 部署文档生成。' >&2
    exit 1
fi
write_connection() {
    printf '[client]\nuser=%s\npassword=%s\ndefault-character-set=utf8mb4\n' "$1" "$2" > "$config"
}
mysql_eams() {
    mysql --defaults-file="$config" --protocol=tcp --host="$db_host" --port="$db_port" \
        --batch --skip-column-names --database=eams "$@"
}
write_connection root "$root_password"

# 已有业务表但无迁移记录，通常是从手动部署恢复的旧库。先停止，避免重放 DDL。
migration_table=$(mysql_eams -e "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'app_schema_migration'")
table_count=$(mysql_eams -e "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE()")
if { [[ $migration_table == 0 ]] && [[ $table_count != 0 ]]; } \
        || { [[ $migration_table == 1 && $table_count -gt 1 ]] \
             && [[ $(mysql_eams -e 'SELECT COUNT(*) FROM app_schema_migration') == 0 ]]; }; then
    echo '数据库已有业务表但没有迁移记录。请保留原库，按 Docker 部署文档另建环境后迁入数据。' >&2
    exit 1
fi
mysql_eams <<'SQL'
CREATE TABLE IF NOT EXISTS app_schema_migration (
    migration_name VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NOT NULL PRIMARY KEY,
    checksum CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    applied_at DATETIME NULL
) ENGINE=InnoDB;
SQL

shopt -s nullglob
files=("$migration_dir"/*.sql)
if (( ${#files[@]} == 0 )); then
    echo '镜像中没有找到数据库迁移。' >&2
    exit 1
fi

# 先检查整套记录。中断、篡改历史 SQL 或拿旧镜像连接新库时直接停止。
recorded=$(mysql_eams -e 'SELECT migration_name, checksum, applied_at FROM app_schema_migration ORDER BY migration_name')
while IFS=$'\t' read -r name checksum applied_at; do
    [[ -n $name ]] || continue
    if [[ ! $name =~ ^[0-9]{3}_[a-z0-9_]+\.sql$ || ! -f $migration_dir/$name ]]; then
        echo "当前镜像不含数据库中已登记的迁移：$name" >&2
        exit 1
    fi
    actual=$(tr -d '\r' < "$migration_dir/$name" | sha256sum)
    if [[ ${actual%% *} != "$checksum" || $applied_at == NULL ]]; then
        echo "迁移 $name 的记录或内容不一致。请先检查数据库和备份。" >&2
        exit 1
    fi
done <<< "$recorded"

pending=()
last_number=-1
for file in "${files[@]}"; do
    name=${file##*/}
    if [[ ! $name =~ ^([0-9]{3})_[a-z0-9_]+\.sql$ ]] || (( 10#${BASH_REMATCH[1]} != last_number + 1 )); then
        echo "迁移必须从 000 起连续编号：$name" >&2
        exit 1
    fi
    last_number=$((10#${BASH_REMATCH[1]}))
    applied=$(mysql_eams -e "SELECT COUNT(*) FROM app_schema_migration WHERE migration_name = '$name'")
    if [[ $applied == 0 ]]; then
        pending+=("$file")
    elif (( ${#pending[@]} > 0 )); then
        echo '数据库中的迁移记录不连续。请先检查数据库和备份。' >&2
        exit 1
    fi
done

for file in "${pending[@]}"; do
    name=${file##*/}
    checksum=$(tr -d '\r' < "$file" | sha256sum)
    echo "执行迁移：$name"
    # MySQL DDL 会隐式提交。先留下未完成记录，失败时保留现场，避免重跑已成功的语句。
    mysql_eams -e "INSERT INTO app_schema_migration (migration_name, checksum) VALUES ('$name', '${checksum%% *}')"
    mysql_eams < "$file"
    mysql_eams -e "UPDATE app_schema_migration SET applied_at = NOW() WHERE migration_name = '$name'"
done

mysql_eams <<SQL
CREATE USER IF NOT EXISTS 'eams_app'@'%' IDENTIFIED BY '$app_password';
GRANT SELECT, INSERT, UPDATE, DELETE ON eams.* TO 'eams_app'@'%';
SQL
# 确认应用密钥仍与数据库一致；重部署不会悄悄改掉已有账号的密码。
write_connection eams_app "$app_password"
mysql_eams -e 'SELECT 1' > /dev/null
echo '数据库已就绪。'
