import React from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { describe, expect, it } from 'vitest';
import { ContractMode } from './ContractMode';

const application = { id: 7, title: 'Backend contractor' };
const configuration = { enabled: true, aiConfigured: true, paypalConfigured: true };
const noop = () => {};

describe('ContractMode', () => {
  it('stays absent while the module is disabled', () => {
    const html = renderToStaticMarkup(<ContractMode application={application} configuration={{ enabled: false }} working={false}/>);
    expect(html).toBe('');
  });

  it('renders an editable evidence-backed draft and explicit PayPal review step', () => {
    const html = renderToStaticMarkup(<ContractMode application={application} configuration={configuration} working={false} proposal={{ id: 3, applicationId: 7, title: 'Backend API delivery', summary: 'Build and document the API.', currencyCode: 'USD', totalAmount: 1000, status: 'DRAFT', reviewedAt: null, items: [{ id: 1, title: 'Implementation', description: 'Build endpoints.', amount: 700, evidence: 'The listing requests REST APIs.' }, { id: 2, title: 'Handover', description: 'Document the service.', amount: 300, evidence: 'The listing requests maintainable delivery.' }] }} onCreate={noop} onUpdate={noop} onCreateInvoice={noop} onSend={noop}/>);

    expect(html).toContain('AI-assisted proposal');
    expect(html).toContain('Review required');
    expect(html).toContain('The listing requests REST APIs.');
    expect(html).toContain('Create PayPal invoice');
    expect(html).toContain('Creating it does not send it');
    expect(html).toContain('Save and confirm the reviewed proposal');
  });

  it('separates invoice creation from the send action', () => {
    const html = renderToStaticMarkup(<ContractMode application={application} configuration={configuration} working={false} proposal={{ id: 3, applicationId: 7, title: 'Backend API delivery', summary: 'Build and document the API.', currencyCode: 'USD', totalAmount: 1000, status: 'INVOICE_CREATED', paypalInvoiceId: 'INV2-DEMO', items: [] }} onCreate={noop} onUpdate={noop} onCreateInvoice={noop} onSend={noop}/>);

    expect(html).toContain('Invoice created');
    expect(html).toContain('PayPal ID INV2-DEMO');
    expect(html).toContain('Send sandbox invoice');
  });
});
