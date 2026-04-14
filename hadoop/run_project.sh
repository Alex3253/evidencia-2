#!/bin/bash
# ============================================================
# run_project.sh – Script completo de ejecución del proyecto
# Netflix WordCount con Hadoop + Docker
#
# Uso: bash run_project.sh
# ============================================================

set -e

echo "============================================================"
echo "  PROYECTO NETFLIX – WORDCOUNT CON HADOOP + DOCKER"
echo "============================================================"

# ── PASO 1: Generar los archivos de datos ────────────────────
echo ""
echo "[PASO 1] Compilando y ejecutando DataGenerator.java..."
mkdir -p out data
javac -d out src/DataGenerator.java
java -cp out DataGenerator

echo "  Archivos generados en ./data/"
ls -lh data/

# ── PASO 2: Compilar WordCount.java ─────────────────────────
echo ""
echo "[PASO 2] Compilando WordCount.java..."
# Asegurar que las librerías de Hadoop estén disponibles localmente
# (solo necesarias para compilar; en Docker ya están en el contenedor)
HADOOP_JARS=""
if [ -n "$HADOOP_HOME" ]; then
    HADOOP_JARS=$(find "$HADOOP_HOME/share/hadoop" -name "*.jar" | tr '\n' ':')
fi

if [ -n "$HADOOP_JARS" ]; then
    javac -cp "$HADOOP_JARS" -d out src/WordCount.java
    echo "  Compilado con librerías Hadoop locales."
else
    echo "  AVISO: HADOOP_HOME no definido. Compilar dentro del contenedor (ver Paso 4)."
fi

# ── PASO 3: Levantar clúster Docker ─────────────────────────
echo ""
echo "[PASO 3] Levantando clúster Hadoop con Docker Compose..."
docker-compose up -d
echo "  Esperando 30 segundos para que los servicios inicien..."
sleep 30

echo "  Verificando contenedores activos:"
docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"

# ── PASO 4: Compilar dentro del contenedor ──────────────────
echo ""
echo "[PASO 4] Compilando WordCount.java dentro del contenedor Namenode..."
docker cp src/WordCount.java namenode:/tmp/WordCount.java
docker exec namenode bash -c "
    javac -cp \$(hadoop classpath) /tmp/WordCount.java -d /tmp/wc_classes/ 2>/dev/null || \
    (mkdir -p /tmp/wc_classes && javac -cp \$(hadoop classpath) /tmp/WordCount.java -d /tmp/wc_classes/)
    cd /tmp/wc_classes && jar cf /tmp/wordcount.jar *.class
    echo '  JAR creado: /tmp/wordcount.jar'
"

# ── PASO 5: Copiar datasets al contenedor ───────────────────
echo ""
echo "[PASO 5] Copiando archivos de datos al contenedor Namenode..."
for f in data/*.txt; do
    docker cp "$f" namenode:/tmp/
    echo "  Copiado: $f"
done

# ── PASO 6: Cargar archivos en HDFS ─────────────────────────
echo ""
echo "[PASO 6] Cargando archivos en HDFS (/input_netflix)..."
docker exec namenode bash -c "
    hdfs dfs -mkdir -p /input_netflix
    hdfs dfs -put -f /tmp/*.txt /input_netflix/
    echo '  Archivos en HDFS:'
    hdfs dfs -ls /input_netflix
"

# ── PASO 7: Ejecutar el Job MapReduce ───────────────────────
echo ""
echo "[PASO 7] Ejecutando WordCount MapReduce..."
docker exec namenode bash -c "
    hdfs dfs -rm -r -f /output_netflix
    hadoop jar /tmp/wordcount.jar WordCount /input_netflix /output_netflix
"

# ── PASO 8: Mostrar resultados ───────────────────────────────
echo ""
echo "[PASO 8] Top 20 palabras más frecuentes:"
echo "─────────────────────────────────────────"
docker exec namenode bash -c "
    hdfs dfs -cat /output_netflix/part-r-00000 | sort -k2 -n -r | head -n 20
"

echo ""
echo "============================================================"
echo "  JOB COMPLETADO EXITOSAMENTE"
echo "  Interfaces web disponibles:"
echo "    HDFS Namenode  →  http://localhost:9870"
echo "    YARN           →  http://localhost:8088"
echo "    History Server →  http://localhost:8188"
echo "============================================================"
