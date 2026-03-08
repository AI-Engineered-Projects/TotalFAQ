package com.ai.engineered.totalfaq.service;

import com.ai.engineered.totalfaq.utils.RagUtiils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.TextReader;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.pdf.ParagraphPdfDocumentReader;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;

@Component
public class IngestionService implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(IngestionService.class);

    private final VectorStore vectorStore;

    @Value("classpath:/docs/Investment_FAQ.pdf")
    private Resource faqPdf;

    @Value("${ingestion.enabled:false}")
    private boolean ingestionEnabled;

    public IngestionService(@Qualifier("qaVectorStore") VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    @Override
    public void run(String... args) throws Exception {
       // ingestPDFDocs(faqPdf); // Commented since we are using API to ingest the docs
    }

    private void ingestPDFDocs(String ingestType, Resource pdfResource) throws IOException {

      //  if (ingestionEnabled) { // Commented since we are using API to ingest the docs
            var docs = getPDFDocuments(ingestType, pdfResource);
            log.info("Ingesting PDF docs: {}, size: {}", pdfResource.getFilename(), docs.size());
            vectorStore.add(docs);
            log.info("Ingested {} documents from pdf successfully", docs.size());
      //  }
    }

    /*private void ingestWordDocs(String ingestType, Resource docResource) throws IOException {

        //  if (ingestionEnabled) { // Commented since we are using API to ingest the docs
        var docs = getWordDocuments(ingestType, docResource);
        log.info("Ingesting Word docs: {}, size: {}", docResource.getFilename(), docs.size());
        vectorStore.add(docs);
        log.info("Ingested {} documents from word doc successfully", docs.size());
        //  }
    }*/

    private void ingestTextDocs(String ingestType, Resource textResource) throws IOException {
        log.info("Ingesting Text Docs");
        TextReader textReader = new TextReader(textResource);
        textReader.getCustomMetadata().put("filename", textResource.getFilename());
        var docs = textReader.get();
        vectorStore.add(docs);
        log.info("Ingested {} documents from text docs successfully", docs.size());
    }

    private List<Document> getPDFDocuments(String ingestType, Resource resource) throws IOException {
        try{
            return switch (ingestType){
                case "page" -> new PagePdfDocumentReader(resource).get(); // Page based PDF reader
                case "paragraph" -> new ParagraphPdfDocumentReader(resource).get(); // Paragraph based PDF reader
                default -> throw new IllegalArgumentException("Unsupported ingestion type: " + ingestType);
            };
        } catch (Exception e){
            log.error("Error while reading Word document: {}", e.getMessage());
            throw new RuntimeException("Error while reading Word document: " + e.getMessage());
        }
    }

    /*private List<Document> getWordDocuments(String ingestType, Resource resource) throws IOException {
        try{
            var docs = new TikaDocumentReader(resource).get();
            return switch (ingestType){
                case "page" -> docs; // Tika reader reads the whole document, so page based is same as whole doc
                case "token" -> {
                    //TokenTextSplitter splitter = new TokenTextSplitter(); -- default
                    TokenTextSplitter splitter = new TokenTextSplitter(250, 150, 10, 5000, true); // Custom
                    yield splitter.apply(docs);
                }
                default -> throw new IllegalArgumentException("Unsupported ingestion type: " + ingestType);
            };
        } catch (Exception e){
            log.error("Error while reading PDF document: {}", e.getMessage());
            throw new RuntimeException("Error while reading PDF document: " + e.getMessage());
        }
    }*/

    public void ingest(byte[] fileContent, String filename, String ingestType) throws IOException {

        log.info("Ingestion service is invoked - ingest with fileName: {}, ingestType: {}", filename, ingestType);
        Resource docSource = new ByteArrayResource(fileContent){
            @Override
            public String getFilename() {
                return filename;
            }
        };

        var fileExtension = RagUtiils.getFileExtension(filename);
        switch(fileExtension) {
            case "pdf" -> {
                log.info("PDF file detected for ingestion: {}", filename);
                ingestPDFDocs(ingestType, docSource);
            }
           /* case "docx" -> {
                log.info("DOCX file detected for ingestion: {}", filename);
                ingestWordDocs(ingestType, docSource);
            }
            case "txt" -> {
                log.info("Text file detected for ingestion: {}", filename);
                ingestTextDocs(ingestType, docSource);
            }*/
            default -> throw new IllegalArgumentException("Unsupported file type for ingestion: " + fileExtension);
        }
        log.info("Ingestion Completed Successfully");
    }
}
