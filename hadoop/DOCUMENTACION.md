# Documentación del Proyecto: Análisis de Feedback de Netflix con Hadoop MapReduce

Este proyecto implementa una solución de Big Data para procesar y analizar grandes volúmenes de comentarios, reseñas y quejas de usuarios de Netflix. Utiliza un clúster de Hadoop sobre Docker para ejecutar un algoritmo MapReduce que identifica las tendencias y términos más frecuentes en el feedback de los clientes.

---

## 1. Arquitectura del Sistema

El sistema se divide en cuatro capas principales:
1.  **Generación de Datos (Simulación):** Creación de datasets realistas.
2.  **Infraestructura (Hadoop + Docker):** Clúster distribuido para procesamiento.
3.  **Procesamiento (MapReduce):** Lógica de limpieza y conteo de palabras.
4.  **Automatización (Scripts):** Orquestación de todo el flujo de trabajo.

---

## 2. Componentes del Código

### A. DataGenerator.java (Simulación de Datos)
Para alimentar el sistema, se desarrolló un generador de datos en Java que crea 5 archivos de texto en el directorio `data/`:
*   `reseñas_series.txt`: Opiniones sobre el contenido episódico.
*   `comentarios_peliculas.txt`: Críticas de largometrajes.
*   `soporte_tecnico_app.txt`: Reportes de errores de la aplicación.
*   `feedback_smart_tv.txt`: Experiencia de usuario en televisores inteligentes.
*   `quejas_suscripciones.txt`: Problemas de facturación y planes.

**Características técnicas:**
*   Genera **1,000 líneas por archivo** mediante plantillas predefinidas.
*   Utiliza aleatoriedad controlada para asegurar una mezcla realista de comentarios positivos y negativos.
*   Asegura la codificación UTF-8 para el manejo correcto de caracteres en español (tildes, ñ).

### B. WordCount.java (Lógica MapReduce)
Es el núcleo del procesamiento distribuido. Su función es contar la frecuencia de palabras significativas, ignorando el "ruido".

*   **Mapper (TokenizerMapper):**
    *   Convierte todo el texto a **minúsculas**.
    *   Limpia el texto eliminando signos de puntuación mediante Regex (`[^a-záéíóúüñ\\s]`).
    *   **Filtro de Stopwords:** Implementa un conjunto (Set) de palabras vacías en español (*el, la, de, que, en, etc.*) para ignorarlas en el conteo.
    *   Filtra palabras de menos de 3 caracteres.
*   **Reducer (IntSumReducer):** Suma las apariciones de cada palabra clave enviada por los mappers.
*   **Combiner:** Se utiliza la misma clase Reducer como Combiner local para reducir el tráfico de red entre los nodos del clúster.

---

## 3. Infraestructura de Contenedores

El archivo `docker-compose.yml` despliega un clúster Hadoop completo con los siguientes nodos:
1.  **Namenode:** Maestro del HDFS (almacena metadatos).
2.  **Datanode:** Almacena los bloques de datos físicos.
3.  **ResourceManager:** Maestro de YARN (gestiona recursos del clúster).
4.  **NodeManager:** Ejecuta las tareas en cada nodo.
5.  **HistoryServer:** Mantiene el registro de los jobs finalizados.
6.  **Hadoop-Init:** Contenedor de "un solo uso" que automatiza la carga de datos al HDFS y arranca el job MapReduce al iniciar el clúster.

---

## 4. Flujo de Ejecución (Paso a Paso)

El script `run_project.sh` automatiza todo el ciclo de vida del proyecto:

1.  **Generación Local:** Compila y ejecuta `DataGenerator.java`.
2.  **Compilación del Job:** Crea el archivo JAR necesario para Hadoop.
3.  **Despliegue de Infraestructura:** Ejecuta `docker-compose up -d`.
4.  **Carga a HDFS:**
    *   Crea el directorio `/input_netflix` en el sistema de archivos distribuido.
    *   Sube los 5 archivos generados al clúster.
5.  **Ejecución del Job:** Envía el JAR al Namenode y arranca el procesamiento MapReduce.
6.  **Análisis de Resultados:** Extrae el archivo de salida HDFS (`/output_netflix/part-r-00000`), ordena las palabras por frecuencia descendente y muestra el **Top 20**.

---

## 5. Resultados Esperados

El sistema permite identificar rápidamente los temas críticos para Netflix:
*   Si palabras como "buffering" o "error" aparecen en el Top 20, indica problemas técnicos.
*   Si aparecen términos como "excelente", "maratón" o "increíble", indica satisfacción con el contenido.
*   Si términos como "precio" o "cancelar" son frecuentes, sugiere insatisfacción con los planes de suscripción.

---

## 6. Puertos de Monitoreo

Una vez ejecutado, se puede monitorear el clúster en:
*   **HDFS (Archivos):** `http://localhost:9870`
*   **YARN (Tareas):** `http://localhost:8088`
*   **History:** `http://localhost:8188`
