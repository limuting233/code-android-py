import hashlib
import mimetypes
from pathlib import Path
from uuid import uuid4

from fastapi import UploadFile
from minio import Minio

from app.core.config import get_settings


class StoredFile:
    def __init__(
        self,
        file_id: str,
        file_name: str,
        path: str,
        bucket_name: str,
        object_name: str,
        content_type: str,
        size: int,
        md5: str,
    ) -> None:
        self.file_id = file_id
        self.file_name = file_name
        self.path = path
        self.bucket_name = bucket_name
        self.object_name = object_name
        self.content_type = content_type
        self.size = size
        self.md5 = md5


class FileStore:
    def __init__(self) -> None:
        self.settings = get_settings()
        self.settings.upload_dir.mkdir(parents=True, exist_ok=True)
        self.client: Minio | None = None
        if self.settings.storage_backend == "minio":
            self.client = Minio(
                self.settings.minio_endpoint,
                access_key=self.settings.minio_access_key,
                secret_key=self.settings.minio_secret_key,
                secure=self.settings.minio_secure,
            )

    async def save(self, file: UploadFile, bucket: str, user_id: int) -> StoredFile:
        data = await file.read()
        filename = file.filename or "upload.bin"
        content_type = file.content_type or mimetypes.guess_type(filename)[0] or "application/octet-stream"
        object_name = f"{user_id}/{uuid4().hex}-{filename}"
        digest = hashlib.md5(data).hexdigest()
        file_id = hashlib.md5(f"{bucket}/{object_name}".encode("utf-8")).hexdigest()

        if self.client:
            if not self.client.bucket_exists(bucket):
                self.client.make_bucket(bucket)
            tmp = self.settings.upload_dir / f"{file_id}.tmp"
            tmp.write_bytes(data)
            self.client.fput_object(bucket, object_name, str(tmp), content_type=content_type)
            tmp.unlink(missing_ok=True)
            path = f"/api/document/download-resource/{file_id}"
        else:
            target = self.settings.upload_dir / bucket / object_name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(data)
            path = f"/api/document/download-resource/{file_id}"

        return StoredFile(file_id, filename, path, bucket, object_name, content_type, len(data), digest)

    def read(self, bucket: str, object_name: str) -> bytes:
        if self.client:
            response = self.client.get_object(bucket, object_name)
            try:
                return response.read()
            finally:
                response.close()
                response.release_conn()
        return (self.settings.upload_dir / bucket / object_name).read_bytes()


file_store = FileStore()
