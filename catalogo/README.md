# Spanish station directory / Catálogo español de emisoras

## English

DialLane searches 923 Spanish station entries offline. The tuner supplies reception and frequencies. The directory matches station names, aliases and 39 RDS programme identification (PI) codes. Regional stations can share frequencies and PI codes. Six assignments from the earlier directory had conflicting station or regional identities in reception logs and were removed from PI matching. Those entries remain searchable by name.

The UTF-8 file [espana.tsv](../src/main/assets/espana.tsv) has one station per line with five tab-separated fields in this order.

| Field | Contents |
| --- | --- |
| Name | Display name |
| Region | Region or station group |
| Artwork ID | Stable 20-character hexadecimal ID, shared by some regional editions |
| Aliases | Alternative station names separated by vertical bars |
| PI | Verified hexadecimal identifiers separated by vertical bars, or empty |

**Artwork.** DialLane draws each station’s initials using a system typeface. On-air artwork from a local tuner and a saved favorite’s artwork take priority. To use your own image, look up the station’s artwork ID in the third column and copy an authorized WebP file named `<id>.webp` to `Android/data/es.sintonia.inicio/files/station-logos/` on the primary external storage. Create the folder if needed. For example, the filename for Cadena SER is `be8a4ac491a51407153a.webp`. Restart the app process after changing local files to refresh its in-memory cache. A missing or unreadable image falls back to the station’s initials. The public package includes no broadcaster logo files.

**Sources.** The names and groups were adapted from the Spanish categories of TDTChannels. DialLane selected entries, grouped variants and added search aliases and RDS matching. The upstream directory is distributed under Apache 2.0. Station names and brands belong to their owners. [Pinned directory](https://github.com/LaQuay/TDTChannels/blob/0944dd91c1e9e532737f20b84b3667c001e1fb08/RADIO.md) · [Upstream license](https://github.com/LaQuay/TDTChannels/blob/0944dd91c1e9e532737f20b84b3667c001e1fb08/LICENSE) · [Upstream notes on logos](https://github.com/LaQuay/TDTChannels/blob/0944dd91c1e9e532737f20b84b3667c001e1fb08/CONTRIBUTING.md#aviso-legal)

The earlier identification list used Peamux and RNE as references. Each PI assignment shipped here links to an independent reception report or a broadcaster’s technical description. A report documents reception at the given place and date. It does not establish a national frequency. [PI sources by station](rds-pi.tsv) · [Peamux reference](https://data.peamux.com/rds/es) · [APK credits](../src/main/assets/avisos.txt)

## Español

DialLane permite buscar 923 emisoras españolas sin conexión. El sintonizador comunica qué señales recibe y en qué frecuencia. El catálogo identifica las emisoras por nombre, alias y 39 códigos de identificación de programa (PI) del sistema RDS. En los registros de recepción hay seis códigos de la edición anterior que corresponden a distintas emisoras o regiones. Esas fichas conservan la búsqueda por nombre.

El archivo [espana.tsv](../src/main/assets/espana.tsv) está en UTF-8 y contiene una emisora por línea. Las cinco columnas, separadas por tabuladores, son el nombre, la región o grupo, el identificador de imagen, los alias y los códigos PI. Los alias y los códigos pueden contener varios valores separados por una barra vertical. Las ediciones territoriales pueden compartir el identificador de imagen.

**Imágenes.** DialLane dibuja las iniciales de cada emisora con una tipografía del sistema. Da prioridad a la imagen que entregue el sintonizador local y a la guardada en favoritos. Para usar una imagen propia o autorizada, busca el identificador en la tercera columna y copia el archivo WebP como `<id>.webp` en `Android/data/es.sintonia.inicio/files/station-logos/` del almacenamiento externo principal. Crea la carpeta si hace falta. Por ejemplo, el archivo de Cadena SER se llamaría `be8a4ac491a51407153a.webp`. Cierra completamente la aplicación y vuelve a abrirla después de cambiar los archivos. Si falta una imagen o falla su lectura, aparecen las iniciales. El paquete público se distribuye sin archivos de logotipos de las emisoras.

**Procedencia.** Los nombres y las categorías proceden del directorio español de TDTChannels, publicado bajo Apache 2.0. DialLane seleccionó las emisoras, agrupó variantes y añadió alias e identificación RDS. Los nombres y las marcas pertenecen a sus titulares. [Directorio de origen](https://github.com/LaQuay/TDTChannels/blob/0944dd91c1e9e532737f20b84b3667c001e1fb08/RADIO.md) · [Licencia de origen](https://github.com/LaQuay/TDTChannels/blob/0944dd91c1e9e532737f20b84b3667c001e1fb08/LICENSE) · [Aviso sobre logotipos](https://github.com/LaQuay/TDTChannels/blob/0944dd91c1e9e532737f20b84b3667c001e1fb08/CONTRIBUTING.md#aviso-legal)

La lista inicial de identificación usó Peamux y RNE como referencias. Cada correspondencia PI distribuida incluye una referencia independiente a una escucha o a documentación técnica del emisor. La escucha acredita una recepción en un lugar y una fecha concretos. La frecuencia puede ser distinta en otras zonas. [Fuentes PI por emisora](rds-pi.tsv) · [Referencia de Peamux](https://data.peamux.com/rds/es) · [Créditos del APK](../src/main/assets/avisos.txt)
