# みなと架空銀行 振込予約管理システム（WildFly に war をデプロイする）
# 事前に ./mvnw -q package で target/transfer.war を作っておくこと
FROM quay.io/wildfly/wildfly:34.0.1.Final-jdk17

ENV TZ=Asia/Tokyo \
    JAVA_OPTS_APPEND="-Duser.timezone=Asia/Tokyo -Dfile.encoding=UTF-8"

# サーバ側の設定（Jakarta Security の有効化など）。理由は DECISIONS.md D12
COPY docker/wildfly-config.cli /tmp/wildfly-config.cli
RUN /opt/jboss/wildfly/bin/jboss-cli.sh --file=/tmp/wildfly-config.cli \
 && rm -rf /opt/jboss/wildfly/standalone/configuration/standalone_xml_history \
           /opt/jboss/wildfly/standalone/data /opt/jboss/wildfly/standalone/log

COPY target/transfer.war /opt/jboss/wildfly/standalone/deployments/transfer.war

EXPOSE 8080
CMD ["/opt/jboss/wildfly/bin/standalone.sh", "-b", "0.0.0.0"]
