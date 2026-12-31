#!/bin/sh
set -eu

# 默认在本机用 HTTP；若宿主机代理终止 HTTPS，就用明确指定的公网协议。
case "${COURSECREATION_PUBLIC_SCHEME:-http}" in
    http) cp /site/nginx.template /site/nginx.conf ;;
    https)
        sed -e 's/X-Forwarded-Proto \$scheme;/X-Forwarded-Proto https;/' \
            -e 's/X-Forwarded-Port \$server_port;/X-Forwarded-Port 443;/' \
            /site/nginx.template > /site/nginx.conf ;;
    *) echo 'COURSECREATION_PUBLIC_SCHEME 必须为 http 或 https。' >&2; exit 1 ;;
esac
exec nginx -p /site/ -c nginx.conf -g 'daemon off;'
