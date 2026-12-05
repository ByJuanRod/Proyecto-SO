# Proyecto Integrador Final: Diseño, Aseguramiento y Observabilidad de un Servicio Linux en Producción

**Asignatura:** Sistemas Operativos (ICC-331)  
**Institución:** Pontificia Universidad Católica Madre y Maestra (PUCMM)  
**Profesor:** Ing. Carlos Alfredo Camacho Guerrero  
**Estudiantes:**
* Juan Antonio Rodríguez Núñez (10160495)
* Angel Thomas Belliard Conill (10161793)

---

## Descripción General

Este repositorio contiene el código fuente, los archivos de configuración del sistema y la documentación técnica correspondiente al despliegue de una infraestructura de servicios reales sobre **Ubuntu Server 26.04 LTS**. El proyecto implementa un demon TCP con concurrencia en Java gestionado por systemd bajo principios de menor privilegio, cuotas de recursos (cgroups v2), endurecimiento de red y SSH, observabilidad en tiempo real con tmux y distribución estandarizada mediante paquetes nativos de Debian.

---

## Guía Rápida de Despliegue y Uso

### 1. Servicio TCP Monitor (`tcp-monitor.service`)

1. **Crear estructura y usuario sin privilegios:**
   ```bash
   sudo mkdir -p /opt/tcp-monitor/src /etc/tcp-monitor /var/log/tcp-monitor
   sudo groupadd --system tcpmon
   sudo useradd --system --gid tcpmon --no-create-home --shell /usr/sbin/nologin tcpmon
   ```

2. **Compilar y configurar permisos mínimos:**
   ```bash
   sudo cp tcp-monitor-service/src/TcpMonitorService.java /opt/tcp-monitor/src/
   sudo cp tcp-monitor-service/config/config.properties /etc/tcp-monitor/
   sudo javac -d /opt/tcp-monitor /opt/tcp-monitor/src/TcpMonitorService.java
   sudo chown -R root:tcpmon /opt/tcp-monitor /etc/tcp-monitor
   sudo chmod 750 /opt/tcp-monitor /etc/tcp-monitor
   sudo chmod 640 /opt/tcp-monitor/*.class /etc/tcp-monitor/config.properties
   sudo chown -R tcpmon:tcpmon /var/log/tcp-monitor
   sudo chmod 750 /var/log/tcp-monitor
   ```

3. **Habilitar e iniciar el demonio en Systemd:**
   ```bash
   sudo cp tcp-monitor-service/systemd/tcp-monitor.service /etc/systemd/system/
   sudo systemctl daemon-reload
   sudo systemctl enable --now tcp-monitor.service
   ```

### 2. Seguridad Perimetral y Acceso Remoto

1. **Aplicar endurecimiento SSH:**
   ```bash
   sudo cp security/99-hardening.conf /etc/ssh/sshd_config.d/
   sudo sshd -t && sudo systemctl restart ssh
   ```

2. **Configurar cortafuegos UFW:**
   ```bash
   sudo ufw default deny incoming
   sudo ufw default allow outgoing
   sudo ufw allow 22/tcp comment 'Acceso SSH'
   sudo ufw allow 9090/tcp comment 'Servicio Java TCP Monitor'
   sudo ufw --force enable
   ```

### 3. Construcción e Instalación del Paquete `.deb` (`pucmm-student-info`)

1. **Compilar JAR y empaquetar:**
   ```bash
   mkdir -p build
   javac -d build student-info-deb/src/StudentInfo.java
   jar --create --file student-info-deb/pucmm-student-info_1.0.0_all/usr/share/pucmm-student-info/student-info.jar --main-class StudentInfo -C build .
   chmod 755 student-info-deb/pucmm-student-info_1.0.0_all/usr/bin/pucmm-info
   dpkg-deb --build student-info-deb/pucmm-student-info_1.0.0_all
   ```

2. **Instalar y ejecutar en el servidor destino:**
   ```bash
   sudo apt update
   sudo apt install -y ./pucmm-student-info_1.0.0_all.deb
   pucmm-info
   ```

---

## Referencias Bibliográficas

* Hausenblas, M. (2022). *Learning Modern Linux: A handbook for the cloud native practitioner*. O'Reilly Media.