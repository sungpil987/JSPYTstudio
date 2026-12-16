printf 'const photos=[' >assets/photos.js
for img in assets/p*.jpg; do
 printf '"data:image/jpeg;base64,' >>assets/photos.js
 base64 -w0 "$img" >>assets/photos.js
 printf '",' >>assets/photos.js
done
echo '];' >>assets/photos.js
