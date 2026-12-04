# Reglas de R8 para la build de release.
# ML Kit, ML Kit GenAI y CameraX traen sus propias reglas dentro de cada AAR.

# ML Kit crea sus registros por reflexión, con el constructor vacío.
# La regla de la biblioteca guarda la clase, pero R8 en modo completo borra el constructor.
# Sin esta regla, la lectura en vivo se cae al primer cuadro (NullPointerException en vision-common).
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    <init>();
}

# Conservá los números de línea para leer los errores de Play Console.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
