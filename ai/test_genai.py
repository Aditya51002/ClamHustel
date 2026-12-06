import asyncio
from google import genai
from pydantic import BaseModel

class Result(BaseModel):
    name: str

async def main():
    client = genai.Client(api_key="fake")
    print(dir(client))
    if hasattr(client, "aio"):
        print("has aio")
    
asyncio.run(main())
