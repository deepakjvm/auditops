set -e
pushd /home/deepak/adjectus/silver2
pushd server
rm -fr src/main/resources/static/*
popd
pushd client
# npx tsc && npx vite build
VITE_BASE_PATH="./" npx vite build
cp -r dist/* ../server/src/main/resources/static
popd
pushd server
mvn clean package
mvn war:war
sudo rm -fr /usr/share/tomcat10/webapps/audit-operations
sudo cp target/silver-0.0.1-SNAPSHOT.war /usr/share/tomcat10/webapps/audit-operations.war
popd
popd
sudo systemctl restart tomcat10
