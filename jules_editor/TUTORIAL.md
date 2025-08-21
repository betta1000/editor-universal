# Cómo Compilar y Usar el Editor de Partidas

Este es un tutorial simple para que puedas usar la herramienta que hemos construido juntos.

## 1. Requisitos

Para poder compilar y ejecutar este programa, necesitas tener instalado el **Java Development Kit (JDK)** en tu computadora. La versión debe ser **16 o más nueva**.

- Si no lo tienes, puedes descargarlo desde la página oficial de Oracle: [Descargar Java JDK](https://www.oracle.com/java/technologies/downloads/)

Para verificar si tienes Java instalado, puedes abrir una terminal o línea de comandos y escribir: `java -version`.

## 2. Compilación

La compilación es el proceso de convertir el código fuente (`.java`) en un programa que la computadora puede ejecutar (`.class`).

1.  Abre una terminal o línea de comandos.
2.  Navega hasta la carpeta principal del proyecto, que se llama `jules_editor`. Deberías ver una carpeta `src` dentro.
3.  Escribe el siguiente comando y presiona Enter:

    ```bash
    javac src/*.java
    ```

Si no aparece ningún error, ¡felicidades! Has compilado el programa con éxito. Ahora tendrás nuevos archivos `.class` dentro de la carpeta `src`.

## 3. Ejecución

Una vez compilado, puedes ejecutar el programa.

1.  Asegúrate de estar todavía en la carpeta `jules_editor` en tu terminal.
2.  Escribe el siguiente comando y presiona Enter:

    ```bash
    java -cp src SaveEditor
    ```

Esto debería abrir la ventana de la aplicación "Universal Save Editor".

## 4. Instrucciones de Uso

### Abrir un Archivo
1.  Haz clic en el botón "Open File".
2.  Se abrirá un explorador de archivos. Puedes seleccionar cualquiera de los archivos compatibles:
    - Archivos de personaje de Neverwinter Nights (`.bic`)
    - Partidas guardadas de Neverwinter Nights (`.sav`)
    - Partidas guardadas de PS4 (que también suelen ser `.sav`, pero el programa las detectará automáticamente por su firma "CPS4").

### Editar los Atributos
- Una vez cargado el archivo, los atributos (Fuerza, Destreza, etc.) aparecerán en las casillas de texto.
- Simplemente cambia el número en la casilla por el nuevo valor que desees.

### Guardar los Cambios
1.  Cuando hayas terminado de editar, haz clic en el botón "Save Changes".
2.  El programa guardará los cambios directamente en el archivo que abriste.

### ¡Importante para Archivos de PS4!
- Para que el guardado de un archivo de PS4 funcione, debes tener el archivo `keystone` (que contiene la clave de seguridad) en la **misma carpeta** que el archivo de guardado que estás editando. Si no, recibirás un error al intentar guardar.

¡Eso es todo! Si tienes algún problema, no dudes en preguntar.
