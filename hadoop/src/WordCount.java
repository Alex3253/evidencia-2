import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.IntWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.Mapper;
import org.apache.hadoop.mapreduce.Reducer;
import org.apache.hadoop.mapreduce.lib.input.FileInputFormat;
import org.apache.hadoop.mapreduce.lib.output.FileOutputFormat;

import java.io.IOException;
import java.util.StringTokenizer;

/**
 * WordCount – Análisis de frecuencia de palabras para Netflix
 *
 * Ejecutar dentro del contenedor Namenode:
 *   hadoop jar wordcount.jar WordCount /input_netflix /output_netflix
 */
public class WordCount {

    // ─────────────────────────────────────────────────────────────
    // MAPPER
    // Entrada : (offset, línea de texto)
    // Salida  : (palabra, 1)
    // ─────────────────────────────────────────────────────────────
    public static class TokenizerMapper
            extends Mapper<Object, Text, Text, IntWritable> {

        private static final IntWritable ONE = new IntWritable(1);
        private final Text word = new Text();

        @Override
        public void map(Object key, Text value, Context context)
                throws IOException, InterruptedException {

            // Convertir línea a minúsculas y quitar signos de puntuación
            String line = value.toString()
                    .toLowerCase()
                    .replaceAll("[^a-záéíóúüñ\\s]", "");

            StringTokenizer tokenizer = new StringTokenizer(line);
            while (tokenizer.hasMoreTokens()) {
                String token = tokenizer.nextToken().trim();
                // Filtrar stopwords comunes en español
                if (!isStopword(token) && token.length() > 2) {
                    word.set(token);
                    context.write(word, ONE);
                }
            }
        }

        /** Stopwords en español — inmutable, lookup O(1). */
        private static final java.util.Set<String> STOPWORDS = buildStopwords();

        private static java.util.Set<String> buildStopwords() {
            java.util.HashSet<String> s = new java.util.HashSet<>(java.util.Arrays.asList(
                // artículos
                "el", "la", "los", "las", "un", "una", "unos", "unas",
                // preposiciones / conjunciones
                "de", "del", "al", "que", "en", "con", "por", "para",
                "pero", "aunque", "como", "cuando", "sin", "sobre", "entre",
                // verbos auxiliares
                "es", "son", "fue", "ser", "hay", "era", "han", "has",
                // pronombres
                "me", "mi", "mis", "tu", "tus", "se", "si", "yo", "nos",
                "le", "lo", "su", "sus", "les",
                // adverbios / determinantes
                "muy", "más", "tan", "ya", "no", "todo", "cada",
                "este", "esta", "estos", "estas", "ese", "esa", "eso", "esto"
            ));
            return java.util.Collections.unmodifiableSet(s);
        }

        private boolean isStopword(String token) {
            return STOPWORDS.contains(token);
        }
    }

    // ─────────────────────────────────────────────────────────────
    // REDUCER
    // Entrada : (palabra, [1, 1, 1, ...])
    // Salida  : (palabra, total)
    // ─────────────────────────────────────────────────────────────
    public static class IntSumReducer
            extends Reducer<Text, IntWritable, Text, IntWritable> {

        private final IntWritable result = new IntWritable();

        @Override
        public void reduce(Text key, Iterable<IntWritable> values, Context context)
                throws IOException, InterruptedException {

            int sum = 0;
            for (IntWritable val : values) {
                sum += val.get();
            }
            result.set(sum);
            context.write(key, result);
        }
    }

    // ─────────────────────────────────────────────────────────────
    // DRIVER (main)
    // ─────────────────────────────────────────────────────────────
    public static void main(String[] args) throws Exception {

        if (args.length < 2) {
            System.err.println("Uso: WordCount <directorio_entrada_hdfs> <directorio_salida_hdfs>");
            System.err.println("Ejemplo: WordCount /input_netflix /output_netflix");
            System.exit(1);
        }

        Configuration conf = new Configuration();

        Job job = Job.getInstance(conf, "Netflix WordCount");
        job.setJarByClass(WordCount.class);

        // Clases Mapper y Reducer
        job.setMapperClass(TokenizerMapper.class);
        job.setReducerClass(IntSumReducer.class);

        // Combiner (mini-reducer local) para reducir tráfico de red
        job.setCombinerClass(IntSumReducer.class);

        // Tipos de clave/valor de salida
        job.setOutputKeyClass(Text.class);
        job.setOutputValueClass(IntWritable.class);

        // Rutas de entrada y salida en HDFS
        FileInputFormat.addInputPath(job, new Path(args[0]));
        FileOutputFormat.setOutputPath(job, new Path(args[1]));

        System.out.println("=== Iniciando Job MapReduce: Netflix WordCount ===");
        System.out.println("Entrada : " + args[0]);
        System.out.println("Salida  : " + args[1]);

        boolean success = job.waitForCompletion(true);
        System.out.println("=== Job finalizado: " + (success ? "EXITOSO" : "FALLIDO") + " ===");
        System.exit(success ? 0 : 1);
    }
}
